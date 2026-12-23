package com.twiggy.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.TestUsers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Which address gets what: the health check, the React page, or a real "not found". */
@SpringBootTest
@AutoConfigureMockMvc
class WebRoutesTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void healthCheckSaysOk() {
        assertThat(mvc.get().uri("/api/health")).hasStatusOk()
                .bodyJson().isStrictlyEqualTo("{\"status\":\"ok\"}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/login", "/orders/42"})
    void reactDrawsThePages(String address) {
        assertThat(mvc.get().uri(address)).hasStatusOk()
                .bodyText().contains("<div id=\"root\">");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/.well-known/oauth-protected-resource", "/assets/missing.js"})
    void programsGetARealNotFound(String address) {
        assertThat(mvc.get().uri(address)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/nope", "/mcp", "/mcp/"})
    void theApiAndTheAiDoorAskForATokenFirst(String address) {
        assertThat(mvc.get().uri(address)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void withATokenAnUnknownApiAddressIsNotFound() throws Exception {
        String bearer = TestUsers.bearer(mvc, "veg", "Pune");

        assertThat(mvc.get().uri("/api/nope").header("Authorization", bearer)).hasStatus(HttpStatus.NOT_FOUND);
    }
}
