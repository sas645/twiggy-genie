package com.twiggy.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.Golden;
import com.twiggy.MovableClock;
import com.twiggy.TestUsers;
import com.twiggy.account.TokenService;
import com.twiggy.cart.CartService;
import com.twiggy.common.Refusal;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Plays the 13 stories of order_scenarios.json, step by step. A step is [what, who, arguments, expected code, fields]. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MovableClock.class)
class OrderScenariosTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    TokenService tokens;

    @Autowired
    CartService carts;

    @Autowired
    OrderService orders;

    @Autowired
    MovableClock clock;

    @Autowired
    JsonMapper json;

    private final Map<String, Long> users = new HashMap<>();
    private final Map<String, String> saved = new HashMap<>();      // the ids a story refers to later: p1, o1, t1

    static Stream<JsonNode> cases() {
        return Golden.cases("order_scenarios");
    }

    @ParameterizedTest
    @MethodSource("cases")
    void storyMatchesGolden(JsonNode story) throws Exception {
        for (String name : story.get("users").propertyNames()) {
            JsonNode user = story.get("users").get(name);
            String bearer = TestUsers.bearer(mvc, user.get(0).asString(), user.get(2).asString(), user.get(3).asInt(),
                    Golden.strings(user.get(1)).toArray(String[]::new));
            users.put(name, tokens.findUser(TokenService.inHeader(bearer)).orElseThrow());
        }
        for (JsonNode step : story.get("steps")) {
            String what = step.get(0).asString();
            JsonNode args = step.get(2);
            if (what.equals("advance_clock")) {
                clock.advance(args.get("seconds").asInt());
                continue;
            }
            String code = "OK";
            JsonNode answer;
            try {
                answer = json.valueToTree(run(what, users.get(step.get(1).asString()), args));
            } catch (Refusal refusal) {
                code = refusal.code().name();
                answer = json.valueToTree(refusal.details());
            }
            assertThat(code).as("%s: %s", story.get("name").asString(), step).isEqualTo(step.get(3).asString());
            remember(args, answer);
            for (String field : step.path(4).propertyNames()) {
                assertThat(answer.get(field)).as("%s in %s", field, step).isEqualTo(step.get(4).get(field));
            }
        }
    }

    private Object run(String what, Long user, JsonNode args) {
        String confirmation = pick(args, "confirmation"), token = pick(args, "token"), order = pick(args, "order");
        return switch (what) {
            case "add_to_cart" -> carts.add(user, args.get("dish_id").asString(), args.get("quantity").asInt());
            case "update_cart_item" -> carts.update(user, args.get("dish_id").asString(), args.get("quantity").asInt());
            case "preview_order" -> orders.preview(user);
            case "place_order" -> orders.place(user, confirmation, token);
            case "track_order" -> orders.track(user, order);
            case "cancel_order" -> orders.cancel(user, order);
            default -> throw new IllegalArgumentException(what);
        };
    }

    /** "confirmation": "p1" means the id saved as p1; "confirmation_literal" is meant word for word. */
    private String pick(JsonNode args, String name) {
        return args.has(name + "_literal") ? args.get(name + "_literal").asString() : saved.get(args.path(name).asString(""));
    }

    private void remember(JsonNode args, JsonNode answer) {
        if (args.has("save_as")) {
            saved.put(args.get("save_as").asString(), answer.get("confirmation_id").asString());
        }
        if (args.has("save_order_as")) {
            saved.put(args.get("save_order_as").asString(), answer.get("order_id").asString());
        }
        if (args.has("save_token_as")) {
            saved.put(args.get("save_token_as").asString(), answer.get("reconfirmation_token").asString());
        }
        if (args.has("same_order_as")) {
            assertThat(answer.get("order_id").asString()).isEqualTo(saved.get(args.get("same_order_as").asString()));
        }
    }
}
