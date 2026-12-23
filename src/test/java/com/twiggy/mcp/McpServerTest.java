package com.twiggy.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twiggy.TestUsers;
import com.twiggy.account.LoginCookie;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

    @Test
    void everyToolSaysWhatItTakesAndWhatItReturns() throws Exception {
        JsonNode list = call(TestUsers.bearer(mvc, "veg", "Pune"), "tools/list", "{}").get("tools");

        assertThat(list.valueStream().map(tool -> tool.get("name").asString())).contains("get_profile", "get_menu");
        assertThat(list.valueStream()).allMatch(tool -> tool.has("inputSchema") && tool.has("outputSchema"));
    }

    @Test
    void getProfileAnswersForTheUserOfTheToken() throws Exception {
        String bearer = TestUsers.bearer(mvc, "jain", "Chennai", "kaju", "sesame");

        JsonNode result = call(bearer, "tools/call", """
                {"name": "get_profile", "arguments": {}}""");

        assertThat(result.get("structuredContent").toString()).isEqualTo("""
                {"diet":"jain","allergens":["tree_nut"],"unverified_allergens":["sesame"],"city":"Chennai",\
                "budget":500,"delivery_address":"City centre, Chennai"}""");
    }

    @Test
    void aRefusalIsAnErrorTheAssistantCanRead() throws Exception {
        JsonNode result = call(TestUsers.bearer(mvc, "veg", "Pune"), "tools/call", """
                {"name": "get_menu", "arguments": {"restaurant_id": "R999"}}""");

        assertThat(result.get("isError").asBoolean()).isTrue();
        assertThat(result.has("structuredContent")).isFalse();      // the TypeScript client would reject it
        JsonNode error = json.readTree(result.get("content").get(0).get("text").asString()).get("error");
        assertThat(error.get("code").asString()).isEqualTo("RESTAURANT_NOT_FOUND");
        assertThat(error.get("hint").asString()).contains("search_restaurants");
    }

    @Test
    void aBugNeverTellsTheCallerWhatBroke() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(1L, null, List.of()));

        assertThatThrownBy(() -> tools.run("broken", userId -> {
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
