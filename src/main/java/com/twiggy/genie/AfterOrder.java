package com.twiggy.genie;

import com.twiggy.genie.ChatRequest.Action;
import com.twiggy.genie.ChatRequest.ActionType;
import com.twiggy.genie.GenieTools.Answer;
import java.util.Map;
import org.springframework.stereotype.Component;

/** "Where is my food?" and "cancel my order", answered from the real order and never from the AI's memory. */
@Component
class AfterOrder {

    void track(Turn turn) {
        Answer order = turn.tools().call("track_order", Map.of());
        if (order.refused()) {
            turn.say("You have no orders yet. What would you like?", "Abhi tak koi order nahi hai. Kya khana hai?");
            return;
        }
        turn.events().send("tracked", order.json());      // the plate shows it too
        String restaurant = order.json().path("restaurant_name").asString();
        int minutes = order.json().path("minutes_remaining").asInt();
        switch (order.json().path("status").asString()) {
            case "PLACED" -> turn.say("%s has your order and will accept it in a moment. About %d min.",
                    "Order %s ke paas hai, abhi accept hoga. Lagbhag %d min.", restaurant, minutes);
            case "ACCEPTED" -> turn.say("%s accepted your order and starts cooking soon. About %d min.",
                    "%s ne order accept kar liya, khana jaldi banna shuru hoga. Lagbhag %d min.", restaurant, minutes);
            case "PREPARING" -> turn.say("%s is cooking your food. About %d min.", "%s aapka khana bana raha hai. Lagbhag %d min.",
                    restaurant, minutes);
            case "OUT_FOR_DELIVERY" -> turn.say("Your food from %s is on its way. About %d min.",
                    "%s se aapka khana nikal chuka hai. Lagbhag %d min.", restaurant, minutes);
            case "DELIVERED" -> turn.say("Your last order, from %s, was delivered.", "%s wala pichhla order deliver ho chuka hai.", restaurant);
            default -> turn.say("Your last order, from %s, was cancelled.", "%s wala pichhla order cancel ho gaya tha.", restaurant);
        }
        if (canBeCancelled(order)) {
            turn.offer("Cancel the order", "Order cancel karo", Action.of(ActionType.cancel_order));
        } else if (minutes == 0) {
            turn.offer("Order the same again", "Wahi order dobara", Action.of(ActionType.reorder));
        }
    }

    /** Cancels the latest order. A cart that isn't ordered yet has nothing to cancel, and we say so. */
    void cancel(Turn turn) {
        Answer order = turn.tools().call("track_order", Map.of());
        if (order.refused()) {
            turn.say("Nothing is ordered, so there is nothing to cancel.", "Kuch order hi nahi hua, toh cancel karne ko kuch nahi hai.");
            return;
        }
        Answer cancelled = turn.tools().call("cancel_order", Map.of("order_id", order.json().path("order_id").asString()));
        if (!cancelled.refused()) {
            turn.say("Cancelled. Nothing will be delivered.", "Cancel ho gaya. Kuch deliver nahi hoga.");
            turn.offer("Order the same again", "Wahi order dobara", Action.of(ActionType.reorder));
            return;
        }
        switch (order.json().path("status").asString()) {
            case "PREPARING" -> turn.say("It's too late to cancel: the kitchen is already cooking.",
                    "Ab cancel nahi ho sakta: khana ban raha hai.");
            case "OUT_FOR_DELIVERY" -> turn.say("It's too late to cancel: your food is on its way.",
                    "Ab cancel nahi ho sakta: khana raaste mein hai.");
            case "DELIVERED" -> turn.say("Your last order is already delivered, so there is nothing to cancel.",
                    "Pichhla order deliver ho chuka hai, toh cancel karne ko kuch nahi hai.");
            case "CANCELLED" -> turn.say("Your last order is already cancelled.", "Pichhla order pehle hi cancel ho chuka hai.");
            default -> turn.say(cancelled.message());
        }
    }

    private static boolean canBeCancelled(Answer order) {
        String status = order.json().path("status").asString();
        return status.equals("PLACED") || status.equals("ACCEPTED");
    }
}
