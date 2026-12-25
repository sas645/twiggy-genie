package com.twiggy.eval;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.TestUsers;
import com.twiggy.account.LoginCookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
class EvalReportTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void aTestUserSeesOnlyTheirOwnCallsCartAndOrders() throws Exception {
        String asha = TestUsers.bearer(mvc, "veg", "Bengaluru");
        String ravi = TestUsers.bearer(mvc, "jain", "Bengaluru");
        addToCart(asha, "D0001");
        addToCart(ravi, "D0001");       // no onion for Jains, so this is refused

        JsonNode ofAsha = report(asha);
        assertThat(ofAsha.get("tool_calls")).hasSize(1);
        assertThat(ofAsha.at("/tool_calls/0/tool").asString()).isEqualTo("add_to_cart");
        assertThat(ofAsha.at("/tool_calls/0/result_code").asString()).isEqualTo("OK");
        assertThat(ofAsha.at("/cart/items/0/dish_id").asString()).isEqualTo("D0001");
        assertThat(ofAsha.get("orders")).isEmpty();

        JsonNode ofRavi = report(ravi);
        assertThat(ofRavi.at("/tool_calls/0/result_code").asString()).isEqualTo("DIET_CONFLICT");
        assertThat(ofRavi.at("/cart/items")).isEmpty();
    }

    @Test
    void otherUsersGetNoReport() {
        assertThat(mvc.get().uri("/api/eval/report")).hasStatus(HttpStatus.UNAUTHORIZED);

        var guest = mvc.post().uri("/api/auth/guest").exchange().getResponse().getCookie(LoginCookie.NAME);
        assertThat(mvc.get().uri("/api/eval/report").cookie(guest)).hasStatus(HttpStatus.FORBIDDEN);
    }

    private void addToCart(String user, String dishId) {
        assertThat(mvc.post().uri("/mcp").header("Authorization", user).contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON).content("""
                        {"jsonrpc": "2.0", "id": 1, "method": "tools/call",
                         "params": {"name": "add_to_cart", "arguments": {"dish_id": "%s", "quantity": 1}}}"""
                        .formatted(dishId))).hasStatusOk();
    }

    private JsonNode report(String user) throws Exception {
        var answer = mvc.get().uri("/api/eval/report").header("Authorization", user).exchange();
        return JsonMapper.builder().build().readTree(answer.getResponse().getContentAsString());
    }
}
