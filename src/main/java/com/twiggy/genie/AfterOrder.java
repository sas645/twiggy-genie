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
            turn.say("You have no orders yet. What would you like?");
            return;
        }
        turn.events().send("tracked", order.json());      // the plate shows it too
        String restaurant = order.json().path("restaurant_name").asString();
        int minutes = order.json().path("minutes_remaining").asInt();
        turn.say(switch (order.json().path("status").asString()) {
            case "PLACED" -> "%s has your order and will accept it in a moment. About %d min.".formatted(restaurant, minutes);
            case "ACCEPTED" -> "%s accepted your order and starts cooking soon. About %d min.".formatted(restaurant, minutes);
            case "PREPARING" -> "%s is cooking your food. About %d min.".formatted(restaurant, minutes);
            case "OUT_FOR_DELIVERY" -> "Your food from %s is on its way. About %d min.".formatted(restaurant, minutes);
            case "DELIVERED" -> "Your last order, from %s, was delivered.".formatted(restaurant);
            default -> "Your last order, from %s, was cancelled.".formatted(restaurant);
        });
        if (canBeCancelled(order)) {
            turn.offer("Cancel the order", Action.of(ActionType.cancel_order));
        } else if (minutes == 0) {
            turn.offer("Order the same again", Action.of(ActionType.reorder));
        }
    }

    /** Cancels the latest order. A cart that isn't ordered yet has nothing to cancel, and we say so. */
    void cancel(Turn turn) {
        Answer order = turn.tools().call("track_order", Map.of());
        if (order.refused()) {
            turn.say("Nothing is ordered, so there is nothing to cancel.");
            return;
        }
        Answer cancelled = turn.tools().call("cancel_order", Map.of("order_id", order.json().path("order_id").asString()));
        if (!cancelled.refused()) {
            turn.say("Cancelled. Nothing will be delivered.");
            turn.offer("Order the same again", Action.of(ActionType.reorder));
            return;
        }
        turn.say(switch (order.json().path("status").asString()) {
            case "PREPARING" -> "It's too late to cancel: the kitchen is already cooking.";
            case "OUT_FOR_DELIVERY" -> "It's too late to cancel: your food is on its way.";
            case "DELIVERED" -> "Your last order is already delivered, so there is nothing to cancel.";
            case "CANCELLED" -> "Your last order is already cancelled.";
            default -> cancelled.message();
        });
    }

    private static boolean canBeCancelled(Answer order) {
        String status = order.json().path("status").asString();
        return status.equals("PLACED") || status.equals("ACCEPTED");
    }
}
