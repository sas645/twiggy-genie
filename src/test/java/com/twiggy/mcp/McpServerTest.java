package com.twiggy.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twiggy.TestUsers;
import com.twiggy.account.LoginCookie;
import com.twiggy.account.TokenService;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The door for AI assistants: who gets in, what they find there, and what a refusal looks like. */
@SpringBootTest
@AutoConfigureMockMvc
class McpServerTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    ToolRunner tools;

    @Autowired
    TokenService tokens;

    @Autowired
    JdbcClient database;

    private final JsonMapper json = JsonMapper.builder().build();

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void nobodyGetsInWithoutABearerToken() {
        MvcTestResult answer = mvc.post().uri("/mcp").contentType(MediaType.APPLICATION_JSON).content("{}").exchange();

        assertThat(answer).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(answer.getResponse().getHeader("WWW-Authenticate")).isEqualTo("Bearer");
    }

    @Test
    void theLoginCookieOfABrowserDoesNotOpenIt() {
        var cookie = mvc.post().uri("/api/auth/guest").exchange().getResponse().getCookie(LoginCookie.NAME);

        assertThat(mvc.get().uri("/api/profile").cookie(cookie)).hasStatusOk();
        assertThat(mvc.get().uri("/mcp").cookie(cookie)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void aGetIsNotAllowedBecauseWeKeepNoSessions() throws Exception {
        assertThat(mvc.get().uri("/mcp").header("Authorization", TestUsers.bearer(mvc, "veg", "Pune")))
                .hasStatus(HttpStatus.METHOD_NOT_ALLOWED);
    }

    /** Name, arguments (a star: must be there) and the hints that tell a client when to ask the user first. */
    @Test
    void everyToolIsDescribedAsPromised() throws Exception {
        JsonNode list = call(TestUsers.bearer(mvc, "veg", "Pune"), "tools/list", "{}").get("tools");

        assertThat(list.valueStream()).allMatch(tool -> tool.has("outputSchema") && !tool.get("description").asString().isBlank());
        assertThat(list.valueStream().map(McpServerTest::summary)).containsExactlyInAnyOrder(
                "search_restaurants query restaurant_name cuisine veg_only max_price min_rating max_eta_minutes spice_min "
                        + "spice_max include_closed limit | read-only repeatable",
                "get_menu restaurant_id* | read-only repeatable",
                "plan_meal people* max_total for_one for_everyone cuisine max_eta_minutes | read-only repeatable",
                "add_to_cart dish_id* quantity |",
                "update_cart_item dish_id* quantity* | repeatable",
                "view_cart | read-only repeatable",
                "preview_order |",
                "place_order confirmation_id* reconfirmation_token | destructive repeatable",
                "track_order order_id | read-only repeatable",
                "cancel_order order_id* | destructive repeatable",
                "get_profile | read-only repeatable");
    }

    private static String summary(JsonNode tool) {
        JsonNode input = tool.get("inputSchema"), hints = tool.get("annotations");
        assertThat(hints.get("openWorldHint").asBoolean()).isFalse();
        var words = new StringBuilder(tool.get("name").asString());
        for (String argument : input.get("properties").propertyNames()) {
            boolean required = input.path("required").valueStream().anyMatch(name -> name.asString().equals(argument));
            words.append(' ').append(argument).append(required ? "*" : "");
        }
        return words.append(" |")
                .append(hints.get("readOnlyHint").asBoolean() ? " read-only" : "")
                .append(hints.get("destructiveHint").asBoolean() ? " destructive" : "")
                .append(hints.get("idempotentHint").asBoolean() ? " repeatable" : "").toString();
    }

    /** What the graders do with their first test user, and what must happen for a Jain one. */
    @Test
    void theSameDishIsAddedForOneUserAndRefusedForAnother() throws Exception {
        String veg = TestUsers.bearer(mvc, "veg", "Bengaluru");
        String jain = TestUsers.bearer(mvc, "jain", "Bengaluru");

        assertThat(tool(veg, "add_to_cart", "{\"dish_id\": \"D0001\"}").get("structuredContent").get("total").asInt())
                .isEqualTo(343);
        assertThat(errorOf(tool(jain, "add_to_cart", "{\"dish_id\": \"D0001\"}")).get("code").asString())
                .isEqualTo("DIET_CONFLICT");
        assertThat(tool(jain, "view_cart", "{}").get("structuredContent").get("items").size()).isZero();
        assertThat(tool(veg, "update_cart_item", "{\"dish_id\": \"D0001\", \"quantity\": 3}")
                .get("structuredContent").get("total").asInt()).isEqualTo(1029);
    }

    @Test
    void searchTakesFilters() throws Exception {
        String bearer = TestUsers.bearer(mvc, "veg", "Bengaluru", "peanut");

        JsonNode found = tool(bearer, "search_restaurants", """
                {"spice_min": 3, "max_price": 300, "max_eta_minutes": 30, "limit": 1}""").get("structuredContent");

        assertThat(found.get("total_matches").asInt()).isEqualTo(8);
        assertThat(found.get("results").size()).isEqualTo(1);
        assertThat(found.get("hidden_by_profile").toString()).isEqualTo("""
                {"ALLERGEN:peanut":5,"DIET:veg":3}""");
    }

    @Test
    void everyCallIsLoggedWithoutAnyKey() throws Exception {
        String bearer = TestUsers.bearer(mvc, "veg", "Pune");
        tool(bearer, "get_menu", "{\"restaurant_id\": \"R999\"}");
        tool(bearer, "get_menu", "{\"restaurant_id\": \"cnf_0123456789abcdef\"}");
        tool(bearer, "get_profile", "{}");

        Long user = tokens.findUser(TokenService.inHeader(bearer)).orElseThrow();
        assertThat(database.sql("select tool || ' ' || args || ' ' || result_code from tool_calls where user_id = ? order by id")
                .param(user).query(String.class).list()).containsExactly(
                        "get_menu {\"restaurant_id\":\"R999\"} RESTAURANT_NOT_FOUND",
                        "get_menu {\"restaurant_id\":\"cnf_...\"} RESTAURANT_NOT_FOUND",
                        "get_profile {} OK");
    }

    @Test
    void getProfileAnswersForTheUserOfTheToken() throws Exception {
        String bearer = TestUsers.bearer(mvc, "jain", "Chennai", "kaju", "sesame");

        JsonNode result = tool(bearer, "get_profile", "{}");

        assertThat(result.get("structuredContent").toString()).isEqualTo("""
                {"diet":"jain","allergens":["tree_nut"],"unverified_allergens":["sesame"],"city":"Chennai",\
                "budget":500,"delivery_address":"City centre, Chennai"}""");
    }

    @Test
    void aRefusalIsAnErrorTheAssistantCanRead() throws Exception {
        JsonNode result = tool(TestUsers.bearer(mvc, "veg", "Pune"), "get_menu", "{\"restaurant_id\": \"R999\"}");

        assertThat(result.get("isError").asBoolean()).isTrue();
        assertThat(result.has("structuredContent")).isFalse();      // the TypeScript client would reject it
        JsonNode error = errorOf(result);
        assertThat(error.get("code").asString()).isEqualTo("RESTAURANT_NOT_FOUND");
        assertThat(error.get("hint").asString()).contains("search_restaurants");
    }

    @Test
    void aBugNeverTellsTheCallerWhatBroke() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(1L, null, List.of()));

        assertThatThrownBy(() -> tools.run(CallToolRequest.builder("broken").build(), userId -> {
            throw new IllegalStateException("password=hunter2");
        })).isInstanceOf(ToolRefusedException.class).hasMessageContaining("INTERNAL_ERROR").hasMessageNotContaining("hunter2");
    }

    @Test
    void brokenJsonNeverShowsOurStackTrace() throws Exception {
        MvcTestResult answer = mvc.post().uri("/mcp").header("Authorization", TestUsers.bearer(mvc, "veg", "Pune"))
                .contentType(MediaType.APPLICATION_JSON).content("{broken").exchange();

        assertThat(answer).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(answer.getResponse().getContentAsString()).isEqualTo("""
                {"error":{"code":-32600,"message":"Invalid message format"}}""");
    }

    private JsonNode tool(String bearer, String name, String arguments) throws Exception {
        return call(bearer, "tools/call", "{\"name\": \"" + name + "\", \"arguments\": " + arguments + "}");
    }

    private JsonNode errorOf(JsonNode result) {
        return json.readTree(result.get("content").get(0).get("text").asString()).get("error");
    }

    /** Sends one MCP message the way curl does: with a plain "Accept: application/json". */
    private JsonNode call(String bearer, String method, String params) throws Exception {
        MvcTestResult answer = mvc.post().uri("/mcp").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON)
                .content("""
                        {"jsonrpc": "2.0", "id": 1, "method": "%s", "params": %s}""".formatted(method, params))
                .exchange();
        assertThat(answer).hasStatusOk();
        return json.readTree(answer.getResponse().getContentAsString()).get("result");
    }
}
