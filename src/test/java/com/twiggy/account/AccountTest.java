package com.twiggy.account;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Sign-up, login, test keys and privacy, all through the real HTTP addresses. */
@SpringBootTest
@AutoConfigureMockMvc
class AccountTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcClient sql;

    @Autowired
    JsonMapper json;

    // ---- the graders' test key

    @Test
    void evalTokenAnswersExactlyOneFieldAndIgnoresUnknownOnes() throws Exception {
        MvcTestResult answer = post("/api/eval/token", """
                {"diet": "jain", "allergens": ["peanuts", "sesame"], "city": "Mumbai", "budget": 700, "mood": "hungry"}""");

        assertThat(answer).hasStatusOk();
        JsonNode body = read(answer);
        assertThat(body.propertyNames()).containsExactly("token");

        JsonNode profile = profileOf(body.get("token").asString());
        assertThat(profile.toString()).isEqualTo("""
                {"diet":"jain","allergens":["peanut"],"unverified_allergens":["sesame"],"city":"Mumbai",\
                "budget":700,"delivery_address":"City centre, Mumbai"}""");
    }

    @Test
    void evalTokenFillsInWhatIsMissing() throws Exception {
        JsonNode profile = profileOf(evalToken("{}"));

        assertThat(profile.toString()).isEqualTo("""
                {"diet":"veg","allergens":[],"unverified_allergens":[],"city":"Bengaluru",\
                "budget":500,"delivery_address":"City centre, Bengaluru"}""");
    }

    @Test
    void evalTokenRefusesWhatItCannotCheck() {
        assertRefused(post("/api/eval/token", """
                {"diet": "keto", "city": "Mumbai"}"""), HttpStatus.BAD_REQUEST, "INVALID_DIET");
        assertRefused(post("/api/eval/token", """
                {"diet": "veg", "city": "Kolkata"}"""), HttpStatus.BAD_REQUEST, "UNSUPPORTED_CITY");
        assertRefused(post("/api/eval/token", """
                {"diet": "veg", "city": "Pune", "budget": 0}"""), HttpStatus.BAD_REQUEST, "INVALID_BUDGET");
        assertRefused(post("/api/eval/token", "{\"diet\":"), HttpStatus.BAD_REQUEST, "INVALID_REQUEST");
        assertRefused(post("/api/eval/token", ""), HttpStatus.BAD_REQUEST, "INVALID_REQUEST");
    }

    // ---- sign-up and login

    @Test
    void signUpSignsInWithACookieThatScriptsCannotRead() throws Exception {
        MvcTestResult answer = signUp(newEmail(), "a-good-password");

        assertThat(answer).hasStatus(HttpStatus.CREATED);
        assertThat(answer.getResponse().getHeader("Set-Cookie"))
                .contains("HttpOnly").contains("Secure").contains("SameSite=Strict");
        assertThat(answer.getResponse().getContentAsString()).doesNotContain("tw_");

        assertThat(mvc.get().uri("/api/profile").cookie(cookieOf(answer))).hasStatusOk()
                .bodyJson().extractingPath("$.profile.diet").isEqualTo("eggetarian");
    }

    @Test
    void anEmailCanSignUpOnlyOnce() {
        String email = newEmail();
        signUp(email, "a-good-password");

        assertRefused(signUp(email.toUpperCase(), "another-password"), HttpStatus.CONFLICT, "EMAIL_TAKEN");
    }

    @Test
    void weakOrTooLongPasswordsAreRefused() {
        assertRefused(signUp(newEmail(), "short"), HttpStatus.BAD_REQUEST, "INVALID_PASSWORD");
        assertRefused(signUp(newEmail(), "x".repeat(73)), HttpStatus.BAD_REQUEST, "INVALID_PASSWORD");
    }

    @Test
    void wrongEmailAndWrongPasswordGetTheSameAnswer() throws Exception {
        String email = newEmail();
        signUp(email, "a-good-password");

        MvcTestResult wrongPassword = logIn(email, "not-my-password");
        MvcTestResult wrongEmail = logIn(newEmail(), "a-good-password");

        assertRefused(wrongPassword, HttpStatus.UNAUTHORIZED, "WRONG_LOGIN");
        assertThat(wrongEmail).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(wrongEmail.getResponse().getContentAsString()).isEqualTo(wrongPassword.getResponse().getContentAsString());
        assertThat(logIn(email, "a-good-password")).hasStatusOk();
    }

    @Test
    void tenWrongTriesLockTheEmailForAWhile() {
        String email = newEmail();
        signUp(email, "a-good-password");
        for (int i = 0; i < 10; i++) {
            logIn(email, "guess-number-" + i);
        }

        assertRefused(logIn(email, "a-good-password"), HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_TRIES");
    }

    @Test
    void theDatabaseHoldsOnlyHashes() throws Exception {
        String email = newEmail();
        signUp(email, "a-good-password");
        String token = evalToken("{}");

        String password = sql.sql("select password_hash from users where email = ?").param(email).query(String.class).single();
        assertThat(password).startsWith("$2a$").doesNotContain("a-good-password");
        assertThat(sql.sql("select token_hash from api_tokens").query(String.class).list())
                .doesNotContain(token).allMatch(hash -> hash.matches("[0-9a-f]{64}"));
    }

    // ---- privacy

    @Test
    void everyoneSeesOnlyTheirOwnProfile() throws Exception {
        String asha = evalToken("""
                {"diet": "jain", "allergens": ["soy"], "city": "Chennai"}""");
        String ravi = evalToken("""
                {"diet": "nonveg", "city": "Delhi"}""");

        assertThat(profileOf(asha).get("city").asString()).isEqualTo("Chennai");
        assertThat(profileOf(ravi).get("city").asString()).isEqualTo("Delhi");

        assertThat(mvc.put().uri("/api/profile").header("Authorization", "Bearer " + ravi)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"diet": "veg", "allergens": [], "city": "Pune", "budget": 300, "address": "12 MG Road"}"""))
                .hasStatusOk();
        assertThat(profileOf(ravi).get("delivery_address").asString()).isEqualTo("12 MG Road");
        assertThat(profileOf(asha).get("city").asString()).isEqualTo("Chennai");
    }

    @Test
    void withoutATokenThereIsNoAnswer() {
        MvcTestResult answer = mvc.get().uri("/api/profile").exchange();

        assertRefused(answer, HttpStatus.UNAUTHORIZED, "NOT_SIGNED_IN");
        assertThat(answer.getResponse().getHeader("WWW-Authenticate")).isEqualTo("Bearer");
        assertThat(mvc.get().uri("/api/profile").header("Authorization", "Bearer tw_made-up")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void loggingOutEndsTheToken() {
        Cookie cookie = cookieOf(signUp(newEmail(), "a-good-password"));

        assertThat(mvc.post().uri("/api/auth/logout").cookie(cookie)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/profile").cookie(cookie)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    // ---- keys for Claude or Cursor

    @Test
    void aNewAppKeyReplacesTheOldOne() throws Exception {
        Cookie cookie = cookieOf(mvc.post().uri("/api/auth/guest").exchange());

        String first = read(mvc.post().uri("/api/tokens").cookie(cookie).exchange()).get("token").asString();
        String second = read(mvc.post().uri("/api/tokens").cookie(cookie).exchange()).get("token").asString();

        assertThat(mvc.get().uri("/api/profile").header("Authorization", "Bearer " + first)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/api/profile").header("Authorization", "Bearer " + second)).hasStatusOk();
        assertThat(mvc.get().uri("/api/profile").cookie(cookie)).hasStatusOk();
    }

    @Test
    void changingTheCityKeepsDietAndAllergens() throws Exception {
        String token = evalToken("""
                {"diet": "jain", "allergens": ["peanut", "sesame"], "city": "Mumbai", "budget": 700}""");

        assertThat(mvc.put().uri("/api/profile").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"city\": \"Pune\"}")).hasStatusOk();

        assertThat(profileOf(token).toString()).isEqualTo("""
                {"diet":"jain","allergens":["peanut"],"unverified_allergens":["sesame"],"city":"Pune",\
                "budget":700,"delivery_address":"City centre, Pune"}""");
    }

    @Test
    void aLongListOfAllergensIsRefused() {
        String words = "\"x\",".repeat(30) + "\"x\"";
        assertRefused(post("/api/eval/token", "{\"allergens\": [" + words + "]}"), HttpStatus.BAD_REQUEST, "INVALID_ALLERGENS");
    }

    @Test
    void twoSignUpsAtOnceMakeOneAccount() throws Exception {
        String email = newEmail();
        var first = CompletableFuture.supplyAsync(() -> signUp(email, "a-good-password").getResponse().getStatus());
        var second = CompletableFuture.supplyAsync(() -> signUp(email, "a-good-password").getResponse().getStatus());

        assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(201, 409);
    }

    @Test
    void logoutEndsABearerKeyToo() throws Exception {
        String bearer = "Bearer " + evalToken("{}");

        assertThat(mvc.post().uri("/api/auth/logout").header("Authorization", bearer)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/profile").header("Authorization", bearer)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    // ---- helpers

    private MvcTestResult post(String address, String body) {
        return mvc.post().uri(address).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private MvcTestResult signUp(String email, String password) {
        return post("/api/auth/signup", """
                {"name": "Asha", "email": "%s", "password": "%s", "profile": {"diet": "egg", "city": "Pune"}}"""
                .formatted(email, password));
    }

    private MvcTestResult logIn(String email, String password) {
        return post("/api/auth/login", """
                {"email": "%s", "password": "%s"}""".formatted(email, password));
    }

    private String evalToken(String body) throws Exception {
        return read(post("/api/eval/token", body)).get("token").asString();
    }

    private JsonNode profileOf(String token) throws Exception {
        return read(mvc.get().uri("/api/profile").header("Authorization", "Bearer " + token).exchange()).get("profile");
    }

    private JsonNode read(MvcTestResult answer) throws Exception {
        return json.readTree(answer.getResponse().getContentAsString());
    }

    private static Cookie cookieOf(MvcTestResult answer) {
        return answer.getResponse().getCookie("twiggy");
    }

    private static String newEmail() {
        return "asha-" + UUID.randomUUID() + "@example.com";
    }

    private static void assertRefused(MvcTestResult answer, HttpStatus status, String code) {
        assertThat(answer).hasStatus(status).bodyJson().extractingPath("$.error.code").isEqualTo(code);
    }
}
