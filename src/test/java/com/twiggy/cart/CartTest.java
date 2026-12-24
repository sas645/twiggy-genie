package com.twiggy.cart;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.Golden;
import com.twiggy.TestUsers;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The cart through its HTTP addresses. */
@SpringBootTest
@AutoConfigureMockMvc
class CartTest {

    @Autowired
    MockMvcTester mvc;

    private final JsonMapper json = JsonMapper.builder().build();

    static Stream<JsonNode> cases() {
        return Golden.cases("add_to_cart");
    }

    @ParameterizedTest
    @MethodSource("cases")
    void addingMatchesGolden(JsonNode c) throws Exception {
        JsonNode profile = c.get("profile");
        String bearer = TestUsers.bearer(mvc, profile.get("diet").asString(), profile.get("city").asString(),
                Golden.strings(profile.get("allergens")).toArray(String[]::new));
        for (JsonNode before : c.get("cart_before")) {
            add(bearer, before.get(0).asString(), before.get(1).asInt());
        }

        JsonNode answer = add(bearer, c.get("dish_id").asString(), c.get("quantity").asInt());

        if (c.get("expected_code").asString().equals("OK")) {
            assertThat(answer.get("items").get(0).get("quantity").asInt()).isEqualTo(c.get("expected_line_quantity").asInt());
        } else {
            assertThat(answer.get("error").get("code").asString()).isEqualTo(c.get("expected_code").asString());
        }
    }

    @Test
    void theAnswerIsTheWholeCart() throws Exception {
        String bearer = TestUsers.bearer(mvc, "veg", "Bengaluru", "sesame");

        assertThat(add(bearer, "D0001", 6).toString()).isEqualTo("""
                {"restaurant_id":"R001","restaurant_name":"Chaat Hub 1","items":[{"dish_id":"D0001",\
                "name":"Mysore Masala Dosa","unit_price":343,"quantity":6,"line_total":2058}],"subtotal":2058,"total":2058,\
                "eta_minutes":36,"budget":500,"warnings":["OVER_BUDGET","NEEDS_RECONFIRMATION","UNVERIFIED_ALLERGENS"]}""");
    }

    @Test
    void zeroTakesTheDishOutAndFreesTheCart() throws Exception {
        String bearer = TestUsers.bearer(mvc, "veg", "Bengaluru");
        add(bearer, "D0001", 2);

        JsonNode empty = send(bearer, HttpMethod.PATCH, "/api/cart/items/D0001", "{\"quantity\": 0}");

        assertThat(empty.toString()).isEqualTo("""
                {"items":[],"subtotal":0,"total":0,"budget":500,"warnings":[]}""");
        assertThat(codeOf(send(bearer, HttpMethod.PATCH, "/api/cart/items/D0001", "{\"quantity\": 1}"))).isEqualTo("NOT_IN_CART");
    }

    @Test
    void anImpossibleQuantityLeavesTheCartAlone() throws Exception {
        String bearer = TestUsers.bearer(mvc, "veg", "Bengaluru");
        add(bearer, "D0001", 2);

        for (String quantity : List.of("51", "-1", "null")) {
            JsonNode answer = send(bearer, HttpMethod.PATCH, "/api/cart/items/D0001", "{\"quantity\": " + quantity + "}");
            assertThat(codeOf(answer)).isEqualTo("INVALID_QUANTITY");
        }
        assertThat(view(bearer).get("items").get(0).get("quantity").asInt()).isEqualTo(2);
    }

    @Test
    void everyoneHasTheirOwnCart() throws Exception {
        String asha = TestUsers.bearer(mvc, "veg", "Bengaluru");
        String ravi = TestUsers.bearer(mvc, "veg", "Bengaluru");
        add(asha, "D0001", 1);

        assertThat(view(ravi).get("items").size()).isZero();
        send(ravi, HttpMethod.DELETE, "/api/cart", "");
        assertThat(view(asha).get("items").size()).isEqualTo(1);
    }

    /** Assistants like to send several tool calls at the same moment. */
    @Test
    void addingAtTheSameMomentLosesNothing() throws Exception {
        String bearer = TestUsers.bearer(mvc, "veg", "Bengaluru");

        List<CompletableFuture<JsonNode>> calls = IntStream.range(0, 8)
                .mapToObj(i -> CompletableFuture.supplyAsync(() -> add(bearer, "D0001", 1)))
                .toList();
        calls.forEach(CompletableFuture::join);

        assertThat(view(bearer).get("items").get(0).get("quantity").asInt()).isEqualTo(8);
    }

    // ---- helpers

    private JsonNode add(String bearer, String dishId, int quantity) {
        return send(bearer, HttpMethod.POST, "/api/cart/items", """
                {"dish_id": "%s", "quantity": %d}""".formatted(dishId, quantity));
    }

    private JsonNode view(String bearer) {
        return send(bearer, HttpMethod.GET, "/api/cart", "");
    }

    private JsonNode send(String bearer, HttpMethod method, String address, String body) {
        MvcTestResult answer = mvc.method(method).uri(address).header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
        return json.readTree(answer.getResponse().getContentAsByteArray());
    }

    private static String codeOf(JsonNode answer) {
        return answer.get("error").get("code").asString();
    }
}
