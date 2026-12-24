package com.twiggy.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.TestUsers;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Orders through their HTTP addresses, and the ways around a yes that the golden stories don't try. */
@SpringBootTest
@AutoConfigureMockMvc
class OrderTest {

    @Autowired
    MockMvcTester mvc;

    private final JsonMapper json = JsonMapper.builder().build();
    private String asha;

    @BeforeEach
    void signIn() throws Exception {
        asha = TestUsers.bearer(mvc, "veg", "Bengaluru");
    }

    @Test
    void aPreviewShowsEverythingAndOrdersNothing() {
        add(6);

        JsonNode preview = preview();

        assertThat(preview.get("confirmation_id").asString()).matches("cnf_[0-9a-f]{32}");
        assertThat(preview.get("expires_in_seconds").asInt()).isEqualTo(300);
        assertThat(preview.get("items").toString()).isEqualTo("""
                [{"dish_id":"D0001","name":"Mysore Masala Dosa","unit_price":343,"quantity":6,"line_total":2058}]""");
        assertThat(preview.get("delivery_address").asString()).isEqualTo("City centre, Bengaluru");
        assertThat(preview.get("warnings").toString()).isEqualTo("""
                ["OVER_BUDGET","NEEDS_RECONFIRMATION"]""");
        assertThat(preview.get("next_step").asString()).contains("RECONFIRMATION_REQUIRED");
        assertThat(send(asha, HttpMethod.GET, "/api/orders", "").size()).isZero();
    }

    @Test
    void anOrderEmptiesTheCartAndCanBeFoundAgain() {
        add(2);

        JsonNode order = place(preview().get("confirmation_id").asString());

        assertThat(order.get("status").asString()).isEqualTo("PLACED");
        assertThat(order.get("total").asInt()).isEqualTo(686);
        assertThat(order.get("delivery_address").asString()).isEqualTo("City centre, Bengaluru");
        assertThat(send(asha, HttpMethod.GET, "/api/cart", "").get("items").size()).isZero();
        assertThat(send(asha, HttpMethod.GET, "/api/orders", "").get(0)).isEqualTo(order);
        assertThat(send(asha, HttpMethod.GET, "/api/orders/" + order.get("order_id").asString(), "")).isEqualTo(order);
    }

    /** A double click, or an assistant that sends the same call twice. */
    @Test
    void theSameYesAtTheSameMomentPlacesOneOrder() {
        add(1);
        String yes = preview().get("confirmation_id").asString();

        List<CompletableFuture<JsonNode>> calls = IntStream.range(0, 4)
                .mapToObj(i -> CompletableFuture.supplyAsync(() -> place(yes))).toList();
        List<JsonNode> answers = calls.stream().map(CompletableFuture::join).toList();

        List<JsonNode> placed = answers.stream().filter(answer -> answer.has("order_id")).toList();
        assertThat(placed).hasSize(1);
        assertThat(answers.stream().filter(answer -> answer.has("error"))).hasSize(3).allSatisfy(answer -> {
            assertThat(codeOf(answer)).isEqualTo("CONFIRMATION_USED");
            assertThat(answer.get("error").get("details").get("order_id")).isEqualTo(placed.get(0).get("order_id"));
        });
        assertThat(send(asha, HttpMethod.GET, "/api/orders", "").size()).isEqualTo(1);
    }

    @Test
    void twoPreviewsOfOneCartAreStillOneOrder() {
        add(1);
        String first = preview().get("confirmation_id").asString();
        String second = preview().get("confirmation_id").asString();

        assertThat(place(second).get("status").asString()).isEqualTo("PLACED");
        assertThat(codeOf(place(first))).isEqualTo("CART_CHANGED");         // the cart is empty now
    }

    /** The yes was for a dish that was safe then. The profile decides again at the last moment. */
    @Test
    void anAllergyAddedAfterThePreviewStopsTheOrder() {
        send(asha, HttpMethod.POST, "/api/cart/items", "{\"dish_id\": \"D0003\"}");
        String yes = preview().get("confirmation_id").asString();
        send(asha, HttpMethod.PUT, "/api/profile", "{\"allergens\": [\"cashew\"]}");

        assertThat(codeOf(place(yes))).isEqualTo("ALLERGEN_CONFLICT");
        assertThat(codeOf(send(asha, HttpMethod.POST, "/api/orders/preview", ""))).isEqualTo("ALLERGEN_CONFLICT");
    }

    /** The preview showed an address, so the yes was for that address too. */
    @Test
    void aNewAddressAfterThePreviewNeedsANewYes() {
        add(1);
        String yes = preview().get("confirmation_id").asString();
        send(asha, HttpMethod.PUT, "/api/profile", "{\"address\": \"12 \\\"New\\\" Street\"}");

        assertThat(codeOf(place(yes))).isEqualTo("CART_CHANGED");
        JsonNode order = place(preview().get("confirmation_id").asString());
        assertThat(order.get("delivery_address").asString()).isEqualTo("12 \"New\" Street");
    }

    @Test
    void aSecondYesWorksOnlyForItsOwnOrder() {
        add(6);
        String first = preview().get("confirmation_id").asString();
        String second = preview().get("confirmation_id").asString();
        JsonNode refused = place(first).get("error");
        String token = refused.get("details").get("reconfirmation_token").asString();

        assertThat(refused.get("code").asString()).isEqualTo("RECONFIRMATION_REQUIRED");
        assertThat(refused.get("details").get("total").asInt()).isEqualTo(2058);
        assertThat(codeOf(place(second, token))).isEqualTo("RECONFIRMATION_INVALID");
        assertThat(codeOf(place(first, ""))).isEqualTo("RECONFIRMATION_REQUIRED");      // empty means left out
        assertThat(place(first, token).get("total").asInt()).isEqualTo(2058);
        assertThat(codeOf(place(first, token))).isEqualTo("CONFIRMATION_USED");
    }

    @Test
    void refusalsHaveTheRightHttpStatus() throws Exception {
        add(1);
        String order = place(preview().get("confirmation_id").asString()).get("order_id").asString();
        String ravi = TestUsers.bearer(mvc, "veg", "Bengaluru");

        assertThat(exchange(ravi, HttpMethod.GET, "/api/orders/" + order, "")).hasStatus(404);
        assertThat(exchange(ravi, HttpMethod.POST, "/api/orders/" + order + "/cancel", "")).hasStatus(404);
        assertThat(exchange(asha, HttpMethod.GET, "/api/orders/7' or '1'='1", "")).hasStatus(404);
        assertThat(exchange(asha, HttpMethod.POST, "/api/orders", "{}")).hasStatus(404);
        assertThat(exchange(asha, HttpMethod.POST, "/api/orders/preview", "")).hasStatus(409);
        assertThat(exchange(asha, HttpMethod.POST, "/api/orders/" + order + "/cancel", "")).hasStatusOk();
        assertThat(exchange(asha, HttpMethod.POST, "/api/orders/" + order + "/cancel", "")).hasStatus(409);
    }

    // ---- helpers

    private void add(int quantity) {
        send(asha, HttpMethod.POST, "/api/cart/items", "{\"dish_id\": \"D0001\", \"quantity\": " + quantity + "}");
    }

    private JsonNode preview() {
        return send(asha, HttpMethod.POST, "/api/orders/preview", "");
    }

    private JsonNode place(String confirmation) {
        return send(asha, HttpMethod.POST, "/api/orders", "{\"confirmation_id\": \"" + confirmation + "\"}");
    }

    private JsonNode place(String confirmation, String token) {
        return send(asha, HttpMethod.POST, "/api/orders", """
                {"confirmation_id": "%s", "reconfirmation_token": "%s"}""".formatted(confirmation, token));
    }

    private JsonNode send(String bearer, HttpMethod method, String address, String body) {
        return json.readTree(exchange(bearer, method, address, body).getResponse().getContentAsByteArray());
    }

    private MvcTestResult exchange(String bearer, HttpMethod method, String address, String body) {
        return mvc.method(method).uri(address).header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private static String codeOf(JsonNode answer) {
        return answer.get("error").get("code").asString();
    }
}
