package com.twiggy.genie;

import com.twiggy.cart.CartLine;
import com.twiggy.cart.CartService;
import com.twiggy.catalog.Catalog;
import com.twiggy.catalog.Dish;
import com.twiggy.genie.ChatRequest.Action;
import com.twiggy.genie.ChatRequest.ActionType;
import com.twiggy.genie.GenieTools.Answer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Buttons and commands that change the cart: one dish, or the whole cart at once (undo, start fresh, order again, a plan).
 * Every single step is a normal tool call, so all the rules are checked again, also for a cart that comes back.
 */
@Component
class CartMoves {

    private static final Pattern PLAN = Pattern.compile("\\[plan: ([^]]*)]");

    private final CartService carts;
    private final Catalog catalog;
    private final OrderQuestion question;

    CartMoves(CartService carts, Catalog catalog, OrderQuestion question) {
        this.carts = carts;
        this.catalog = catalog;
        this.question = question;
    }

    /** What is in the cart now, dish id to quantity. */
    Map<String, Integer> contents(Long userId) {
        return carts.view(userId).items().stream()
                .collect(Collectors.toMap(CartLine::dishId, CartLine::quantity, (a, b) -> a, LinkedHashMap::new));
    }

    void changeOne(Turn turn, String tool, Map<String, Object> args) {
        Answer cart = turn.tools().call(tool, args);
        if (cart.refused()) {
            turn.say(cart.message());
            wayOut(turn, cart, String.valueOf(args.get("dish_id")));
        } else if (cart.json().path("items").isEmpty()) {
            sayItIsEmpty(turn, "Your plate is empty now.", "Aapki plate ab khaali hai.");
        } else {
            turn.say("It's on your plate.", "Plate mein aa gaya.");
            question.preview(turn);
        }
    }

    /** A refusal is never the end of the road. */
    private void wayOut(Turn turn, Answer refused, String dishId) {
        if (turn.tools().otherKitchen() != null) {
            turn.say("One order comes from one kitchen, so which one is it?", "Ek order ek hi kitchen se aata hai, toh kaunsa rakhein?");
            offerToStartFresh(turn);
        } else if (List.of("ALLERGEN_CONFLICT", "DIET_CONFLICT", "RESTAURANT_CLOSED").contains(refused.code())) {
            catalog.dish(dishId).ifPresent(dish -> {
                String name = dish.name().replaceAll("\\s*\\(.*", "");
                turn.offer(turn.in("Find %s I can order", "%s jo main order kar sakoon", name), Action.search(Map.of("query", name)));
            });
        }
    }

    /** One order comes from one kitchen. So there are two honest choices, and the person makes them. */
    void offerToStartFresh(Turn turn) {
        catalog.dish(turn.tools().otherKitchen()).ifPresent(dish -> {
            turn.offer(turn.in("Start fresh with %s", "%s se nayi plate", dish.name()), Action.dish(ActionType.start_fresh, dish.id(), 1));
            turn.offer("Keep my plate", "Meri plate rehne do", Action.of(ActionType.review));
        });
    }

    void startFresh(Turn turn, String dishId, int quantity) {
        Answer refused = setTo(turn, Map.of(dishId, quantity));
        if (refused != null) {
            turn.say(refused.message());
            turn.say("Your plate is as it was.", "Aapki plate waisi hi hai.");
            wayOut(turn, refused, dishId);
        } else {
            turn.say("Fresh plate.", "Nayi plate.");
            question.preview(turn);
        }
    }

    void putOnPlate(Turn turn, Map<String, Integer> dishes) {
        Answer refused = setTo(turn, dishes);
        if (refused != null) {
            turn.say(refused.message());
            turn.say("Your plate is as it was.", "Aapki plate waisi hi hai.");
        } else {
            turn.say("It's all on your plate.", "Sab plate mein aa gaya.");
            question.preview(turn);
        }
    }

    void undo(Turn turn) {
        Map<String, Integer> before = turn.chat().cartBefore();
        if (before == null) {
            turn.say("There is nothing to undo.", "Wapas karne ko kuch nahi hai.");
            return;
        }
        Answer refused = setTo(turn, before);
        if (refused != null) {
            turn.say("I can't bring that back: %s", "Yeh wapas nahi aa sakta: %s", refused.message());
        } else if (before.isEmpty()) {
            sayItIsEmpty(turn, "Undone. Your plate is empty again.", "Wapas kar diya. Plate phir se khaali hai.");
        } else {
            turn.say("Undone.", "Wapas kar diya.");
            question.preview(turn);
        }
    }

    void empty(Turn turn) {
        if (contents(turn.userId()).isEmpty()) {
            turn.say("Your plate is already empty. What would you like?", "Aapki plate pehle se khaali hai. Kya khana hai?");
        } else {
            setTo(turn, Map.of());
            sayItIsEmpty(turn, "Your plate is empty now.", "Aapki plate ab khaali hai.");
        }
    }

    /** An old order once more, without an id the last one. Prices, rules and opening are checked today, not as they were. */
    void orderAgain(Turn turn, @Nullable String orderId) {
        Answer last = turn.tools().call("track_order", orderId == null ? Map.of() : Map.of("order_id", orderId));
        if (last.refused()) {
            if (orderId != null) {
                turn.say(last.message());
            } else {
                turn.say("You haven't ordered here yet, so I don't know your usual. What would you like today?",
                        "Aapne yahan abhi tak kuch order nahi kiya, toh aapka usual pata nahi. Aaj kya khana hai?");
            }
            return;
        }
        Map<String, Integer> dishes = new LinkedHashMap<>();
        last.json().path("items").forEach(line -> dishes.put(line.path("dish_id").asString(), line.path("quantity").asInt()));
        Answer refused = setTo(turn, dishes);
        if (refused != null) {
            turn.say("I can't repeat that order: %s", "Yeh order dobara nahi ho sakta: %s", refused.message());
        } else {
            String same = orderId == null ? turn.in("Same as last time", "Pichhli baar wala") : turn.in("The same again", "Wahi dobara");
            turn.say("%s, from %s.", "%s, %s se.", same, last.json().path("restaurant_name").asString());
            question.preview(turn);
        }
    }

    private void sayItIsEmpty(Turn turn, String english, String hinglish) {
        turn.chat().forgetOrder();
        turn.say(english, hinglish);
        turn.offer("Undo", "Wapas karo", Action.of(ActionType.undo));
    }

    /** Makes the cart hold exactly this. When a rule says no to one dish, the old cart comes back and we return the refusal. */
    private @Nullable Answer setTo(Turn turn, Map<String, Integer> wanted) {
        Map<String, Integer> old = contents(turn.userId());
        Answer refused = change(turn, old, wanted);
        if (refused != null) {
            change(turn, contents(turn.userId()), old);
        }
        return refused;
    }

    /** Takes off first, then adds: the cart may belong to another restaurant. */
    private static @Nullable Answer change(Turn turn, Map<String, Integer> from, Map<String, Integer> to) {
        for (String dishId : from.keySet()) {
            if (!to.containsKey(dishId)) {
                turn.tools().call("update_cart_item", Map.of("dish_id", dishId, "quantity", 0));
            }
        }
        for (var dish : to.entrySet()) {
            int already = from.getOrDefault(dish.getKey(), 0);
            if (already != dish.getValue()) {
                Answer answer = turn.tools().call(already == 0 ? "add_to_cart" : "update_cart_item",
                        Map.of("dish_id", dish.getKey(), "quantity", dish.getValue()));
                if (answer.refused()) {
                    return answer;
                }
            }
        }
        return null;
    }

    /** The plan that was the last thing Genie showed, or an empty map. It is kept in the chat's memory, like the pictures. */
    static Map<String, Integer> planIn(@Nullable ChatMessage last) {
        Map<String, Integer> plan = new LinkedHashMap<>();
        if (last != null && last.role() == ChatMessage.Role.assistant) {
            var found = PLAN.matcher(last.content());
            if (found.find()) {
                for (String dish : found.group(1).split(", ")) {
                    String[] parts = dish.split(" x");
                    plan.put(parts[0], Integer.valueOf(parts[1]));
                }
            }
        }
        return plan;
    }
}
