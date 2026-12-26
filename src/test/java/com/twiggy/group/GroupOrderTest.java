package com.twiggy.group;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.TestUsers;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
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

/** A cart that friends fill through a link, and everything a friend must not be able to do with it. */
@SpringBootTest
@AutoConfigureMockMvc
class GroupOrderTest {

    @Autowired
    MockMvcTester mvc;

    private final JsonMapper json = JsonMapper.builder().build();
    private String priya;
    private String ravi;
    private String link;

    @BeforeEach
    void priyaSharesHerCart() throws Exception {
        priya = TestUsers.bearer(mvc, "veg", "Bengaluru");
        ravi = TestUsers.bearer(mvc, "nonveg", "Pune");        // where a friend lives doesn't matter: it goes to the host
        send(priya, HttpMethod.POST, "/api/cart/items", "{\"dish_id\": \"D0001\", \"quantity\": 1}");
        link = "/api/group-orders/" + open(priya).get("code").asString();
    }

    @Test
    void aFriendsDishLandsInTheHostsCart() {
        JsonNode seen = want(ravi, "D0001", 2, "Ravi");

        assertThat(cartOf(priya)).isEqualTo("D0001:3");
        assertThat(cartOf(ravi)).isEmpty();
        assertThat(seen.get("items").get(0).get("parts").toString()).isEqualTo("""
                [{"person":"Test","quantity":1,"you":false},{"person":"Ravi","quantity":2,"you":true}]""");
        assertThat(seen.get("total").asInt()).isEqualTo(3 * 343);
    }

    @Test
    void aFriendTakesOnlyTheirOwnPartOut() {
        want(ravi, "D0001", 2, "Ravi");
        want(ravi, "D0001", 0, "Ravi");

        assertThat(cartOf(priya)).isEqualTo("D0001:1");
        assertThat(want(ravi, "D0001", 0, "Ravi").get("items").get(0).get("quantity").asInt()).isEqualTo(1);
    }

    @Test
    void whatTheHostTookOffDoesNotComeBack() {
        want(ravi, "D0001", 2, "Ravi");
        send(priya, HttpMethod.PATCH, "/api/cart/items/D0001", "{\"quantity\": 0}");

        assertThat(yours(send(ravi, HttpMethod.GET, link, ""), "D0001")).isZero();
        want(ravi, "D0001", 1, "Ravi");
        assertThat(cartOf(priya)).isEqualTo("D0001:1");
    }

    /** Every dish of the menu, for a friend and a host with other rules: only what both may eat gets into the cart. */
    @Test
    void aDishMustFitTheFriendAndTheHost() throws Exception {
        String host = TestUsers.bearer(mvc, "eggetarian", "Bengaluru", "peanut");
        String friend = TestUsers.bearer(mvc, "veg", "Bengaluru", "gluten");
        JsonNode menu = null;
        for (JsonNode dish : send(host, HttpMethod.GET, "/api/restaurants/R001/menu", "").get("dishes")) {
            if (menu == null && dish.get("allowed_for_you").asBoolean()) {
                send(host, HttpMethod.POST, "/api/cart/items", "{\"dish_id\": \"" + dish.get("dish_id").asString() + "\"}");
                link = "/api/group-orders/" + open(host).get("code").asString();
                menu = send(friend, HttpMethod.GET, link, "").get("menu");
            }
        }
        List<String> answers = new ArrayList<>();
        for (JsonNode dish : menu) {
            JsonNode answer = want(friend, dish.get("dish_id").asString(), 1, "Asha");
            boolean fitsFriend = dish.get("blocked_reasons").isEmpty();
            String code = answer.has("error") ? answer.get("error").get("code").asString() : "OK";
            answers.add(code);
            if (!fitsFriend) {
                assertThat(code).isIn("ALLERGEN_CONFLICT", "DIET_CONFLICT");
            } else {
                assertThat(code).isEqualTo(dish.get("fits_host").asBoolean() ? "OK" : "HOST_CANT_ORDER");
            }
            if (code.equals("HOST_CANT_ORDER")) {
                assertThat(answer.toString()).doesNotContain("peanut");
            }
        }
        assertThat(answers).contains("OK", "ALLERGEN_CONFLICT", "HOST_CANT_ORDER");
    }

    @Test
    void onlyDishesOfThisRestaurant() {
        assertThat(codeOf(want(ravi, "D0151", 1, "Ravi"))).isEqualTo("DISH_NOT_FOUND");
        assertThat(codeOf(want(ravi, "D0001", 21, "Ravi"))).isEqualTo("INVALID_QUANTITY");
        assertThat(codeOf(want(ravi, "D0001", -1, "Ravi"))).isEqualTo("INVALID_QUANTITY");
        assertThat(cartOf(priya)).isEqualTo("D0001:1");
    }

    /** The host said yes to a total. A friend can't slip another dish into it. */
    @Test
    void aDishAddedAfterThePreviewNeedsANewYes() {
        String confirmation = send(priya, HttpMethod.POST, "/api/orders/preview", "").get("confirmation_id").asString();
        want(ravi, "D0001", 1, "Ravi");

        assertThat(codeOf(place(priya, confirmation))).isEqualTo("CART_CHANGED");
        assertThat(send(priya, HttpMethod.GET, "/api/orders", "").size()).isZero();
    }

    @Test
    void theLinkEndsWithTheOrder() {
        want(ravi, "D0001", 1, "Ravi");
        String confirmation = send(priya, HttpMethod.POST, "/api/orders/preview", "").get("confirmation_id").asString();
        assertThat(place(priya, confirmation).get("total").asInt()).isEqualTo(2 * 343);

        assertThat(codeOf(want(ravi, "D0001", 1, "Ravi"))).isEqualTo("GROUP_CLOSED");
        assertThat(send(ravi, HttpMethod.GET, link, "").get("status").asString()).isEqualTo("ORDERED");
        assertThat(cartOf(priya)).isEmpty();
    }

    @Test
    void theHostCanStopSharing() {
        send(priya, HttpMethod.DELETE, "/api/group-orders/mine", "");

        JsonNode seen = send(ravi, HttpMethod.GET, link, "");
        assertThat(seen.get("status").asString()).isEqualTo("CLOSED");
        assertThat(seen.get("items").size()).isZero();
        assertThat(codeOf(want(ravi, "D0001", 1, "Ravi"))).isEqualTo("GROUP_CLOSED");
        assertThat("/api/group-orders/" + open(priya).get("code").asString()).isNotEqualTo(link);
    }

    @Test
    void theLinkShowsNothingPrivate() {
        send(priya, HttpMethod.PUT, "/api/profile", "{\"address\": \"12 Secret Street\", \"budget\": 4321, \"allergens\": [\"soy\"]}");

        assertThat(send(ravi, HttpMethod.GET, link, "").toString()).doesNotContain("Secret", "4321", "soy");
        assertThat(codeOf(send(ravi, HttpMethod.GET, "/api/group-orders/abc", ""))).isEqualTo("GROUP_NOT_FOUND");
        assertThat(mvc.get().uri(link)).hasStatus(401);
        assertThat(mvc.get().uri("/api/group-orders/mine").header("Authorization", ravi)).hasStatus(204);
    }

    @Test
    void askingTwiceGivesTheSameLink() {
        assertThat("/api/group-orders/" + open(priya).get("code").asString()).isEqualTo(link);
        assertThat(codeOf(open(ravi))).isEqualTo("CART_EMPTY");
    }

    @Test
    void friendsAtTheSameMomentLoseNothing() {
        List<String> friends = IntStream.range(0, 6).mapToObj(i -> friend()).toList();

        friends.stream().map(friend -> CompletableFuture.runAsync(() -> want(friend, "D0001", 1, "Friend"))).toList()
                .forEach(CompletableFuture::join);

        assertThat(cartOf(priya)).isEqualTo("D0001:7");
        assertThat(send(ravi, HttpMethod.GET, link, "").get("items").get(0).get("parts").size()).isEqualTo(7);
    }

    private String friend() {
        try {
            return TestUsers.bearer(mvc, "veg", "Bengaluru");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private JsonNode open(String who) { return send(who, HttpMethod.POST, "/api/group-orders", ""); }

    private JsonNode want(String who, String dishId, int quantity, String name) {
        return send(who, HttpMethod.PUT, link + "/dishes/" + dishId,
                "{\"quantity\": " + quantity + ", \"person\": \"" + name + "\"}");
    }

    private JsonNode place(String who, String confirmation) {
        return send(who, HttpMethod.POST, "/api/orders", "{\"confirmation_id\": \"" + confirmation + "\"}");
    }

    /** The cart as text, like D0001:2. */
    private String cartOf(String who) {
        StringBuilder text = new StringBuilder();
        send(who, HttpMethod.GET, "/api/cart", "").get("items")
                .forEach(line -> text.append(line.get("dish_id").asString()).append(':').append(line.get("quantity").asInt()));
        return text.toString();
    }

    private static int yours(JsonNode view, String dishId) {
        for (JsonNode dish : view.get("menu")) {
            if (dish.get("dish_id").asString().equals(dishId)) {
                return dish.get("yours").asInt();
            }
        }
        throw new AssertionError("no " + dishId + " on the menu");
    }

    private static String codeOf(JsonNode answer) { return answer.get("error").get("code").asString(); }

    private JsonNode send(String who, HttpMethod method, String path, String content) {
        String text = body(mvc.method(method).uri(path).header("Authorization", who).contentType(MediaType.APPLICATION_JSON)
                .content(content).exchange());
        return text.isEmpty() ? json.createObjectNode() : json.readTree(text);
    }

    private static String body(MvcTestResult result) {
        try {
            return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
