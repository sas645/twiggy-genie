package com.twiggy.genie;

import com.twiggy.account.Language;
import com.twiggy.cart.CartLine;
import com.twiggy.cart.CartService;
import com.twiggy.common.Refusal;
import com.twiggy.genie.ChatRequest.Action;
import com.twiggy.genie.ChatRequest.ActionType;
import com.twiggy.genie.Conversation.Stage;
import com.twiggy.genie.GenieTools.Answer;
import com.twiggy.profile.ProfileService;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** From the card to the order: "Shall I place the order?", the yes, the second yes, and everything that can be in the way. */
@Component
class OrderQuestion {

    private final CartService carts;
    private final ProfileService profiles;
    private final MoreDishes moreDishes;

    OrderQuestion(CartService carts, ProfileService profiles, MoreDishes moreDishes) {
        this.carts = carts;
        this.profiles = profiles;
        this.moreDishes = moreDishes;
    }

    static String inWords(Language language) { return language.pick("Shall I place the order?", "Order place kar doon?"); }

    void preview(Turn turn) {
        Answer preview = turn.tools().call("preview_order", Map.of());
        if (preview.refused()) {
            turn.chat().forgetOrder();
            turn.say(preview.message());
            offerToTakeOff(turn);
        } else {
            ask(turn, preview);
        }
    }

    /** Shows the card and asks for the yes, or first asks about a total above the amount typed in the chat. */
    void ask(Turn turn, Answer preview) {
        String id = preview.json().path("confirmation_id").asString();
        Integer limit = turn.chat().said().money();
        turn.tools().hidePreview();
        if (turn.chat().said().isAboveMoney(preview.total())) {
            turn.chat().askAboutMoney(id);
            turn.say("That's %s, above the %s you asked for. Keep it, or shall I find something cheaper?",
                    "Yeh %s ka hai, aapke %s se zyada. Rakhein, ya kuch sasta dhoondhoon?", rupees(preview.total()), rupees(limit));
            turn.offer("Keep it", "Yahi rakho", Action.of(ActionType.review));
            turn.suggest(turn.in("Find something cheaper", "Kuch sasta dikhao"));
            offerUndo(turn);
            return;
        }
        turn.events().send("preview", preview.json());
        turn.chat().askForYes(id);
        if (!turn.reply().asksForTheYes()) {
            turn.say("%s, with you in about %d min.", "%s, lagbhag %d min mein aapke paas.", rupees(preview.total()), preview.minutes());
            turn.say(inWords(turn.language()));
        }
        turn.offer("Yes, place it", "Haan, order karo", Action.confirm(id));
        offerUndo(turn);
        if (turn.tools().cartChanged()) {
            moreDishes.fromTheSameKitchen(turn, preview);
        }
    }

    private static void offerUndo(Turn turn) {
        if (turn.tools().cartChanged()) {
            turn.offer("Undo", "Wapas karo", Action.of(ActionType.undo));
        }
    }

    void yes(Turn turn) {
        if (turn.chat().stage() == Stage.OVER_LIMIT) {
            showCard(turn);
        } else {
            place(turn, turn.chat().confirmationId());
        }
    }

    void no(Turn turn) {
        turn.chat().forgetOrder();
        turn.events().send("card_closed", Map.of());
        turn.say("Okay, nothing is ordered. Your cart stays as it is.", "Theek hai, kuch order nahi hua. Cart waisa hi hai.");
        var cart = carts.view(turn.userId());
        if (!cart.items().isEmpty()) {
            if (turn.chat().cartBefore() != null) {
                turn.offer("Undo the last change", "Pichhla badlav wapas karo", Action.of(ActionType.undo));
            }
            turn.offer(turn.in("More from %s", "%s se aur bhi", cart.restaurantName()), Action.menu(cart.restaurantId()));
            turn.offer("Empty my plate", "Plate khaali karo", Action.of(ActionType.empty));
        }
    }

    /** "Keep it", said to the money question, only shows the card; the order still needs its own yes. */
    void showCard(Turn turn) {
        if (turn.chat().stage() == Stage.OVER_LIMIT) {
            turn.chat().forgetSpendingLimit();
        }
        preview(turn);
    }

    void place(Turn turn, String confirmationId) {
        Conversation chat = turn.chat();
        Refusal ruledOut = ruledOutInCart(turn);        // said after the card was shown
        if (ruledOut != null) {
            chat.forgetOrder();
            turn.say(ruledOut.getMessage());
            offerToTakeOff(turn);
            return;
        }
        boolean second = chat.stage() == Stage.AWAITING_SECOND_YES && confirmationId.equals(chat.confirmationId());
        Answer order = turn.tools().call("place_order", second
                ? Map.of("confirmation_id", confirmationId, "reconfirmation_token", chat.reconfirmationToken())
                : Map.of("confirmation_id", confirmationId));
        Details details = new Details(order);

        switch (order.code()) {
            case "OK" -> {
                chat.forgetOrder();
                chat.forgetCart();
                turn.say("Done, your order is placed: %s, with you in about %d min.",
                        "Ho gaya, order place kar diya: %s, lagbhag %d min mein aapke paas.", rupees(order.total()), order.minutes());
                turn.offer("Where is my food?", "Mera khana kahan hai?", Action.of(ActionType.track));
                turn.offer("Cancel the order", "Order cancel karo", Action.of(ActionType.cancel_order));
            }
            case "RECONFIRMATION_REQUIRED" -> {
                int total = details.number("total");
                chat.askForSecondYes(confirmationId, details.text("reconfirmation_token"));
                turn.events().send("second_yes", Map.of("confirmation_id", confirmationId, "total", total));
                turn.say("That's %s. Anything above ₹2,000 needs a second yes from you. Still good?",
                        "Yeh %s ka hai. ₹2,000 se upar ke order ke liye ek aur haan chahiye. Pakka?", rupees(total));
                turn.offer("Yes, place it", "Haan, order karo", Action.confirm(confirmationId));
            }
            case "CART_CHANGED", "CONFIRMATION_EXPIRED", "RECONFIRMATION_INVALID" -> {
                if (order.code().equals("CONFIRMATION_EXPIRED")) {
                    turn.say("That card is older than 5 minutes, so here is a fresh one.",
                            "Woh card 5 minute se purana hai, isliye yeh naya hai.");
                } else {
                    turn.say("Something changed since that card, so here is a new one.",
                            "Us card ke baad kuch badal gaya, isliye yeh naya hai.");
                }
                preview(turn);
            }
            case "CONFIRMATION_USED" -> {       // a second click, or a retry after a lost answer
                chat.forgetOrder();
                Answer placed = turn.tools().call("track_order", Map.of("order_id", details.text("order_id")));
                if (!placed.refused()) {
                    turn.events().send("order", placed.json());
                }
                turn.say("That order is already placed, so I didn't order it twice.",
                        "Yeh order pehle hi place ho chuka hai, isliye dobara nahi kiya.");
            }
            default -> {
                chat.forgetOrder();
                turn.say(order.message());
                offerToTakeOff(turn);
            }
        }
    }

    @Nullable Refusal ruledOutInCart(Turn turn) {
        return turn.tools().ruledOut(dishIdsInCart(turn));
    }

    /** A rule changed after the dish was added. "You can't have this" helps only together with a way out. */
    void offerToTakeOff(Turn turn) {
        for (CartLine line : carts.view(turn.userId()).items()) {
            if (turn.tools().isBlocked(profiles.of(turn.userId()), line.dishId())) {
                turn.offer(turn.in("Take %s off", "%s hatao", line.name()), Action.dish(ActionType.set_quantity, line.dishId(), 0));
            }
        }
    }

    private List<String> dishIdsInCart(Turn turn) {
        return carts.view(turn.userId()).items().stream().map(CartLine::dishId).toList();
    }

    private record Details(Answer refusal) {
        String text(String field) { return refusal.json().path("details").path(field).asString(""); }

        int number(String field) { return refusal.json().path("details").path(field).asInt(); }
    }

    static String rupees(int amount) { return "₹" + String.format(Locale.ENGLISH, "%,d", amount); }
}
