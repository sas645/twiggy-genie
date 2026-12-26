package com.twiggy.genie;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** Something typed, or a button. Without a conversation_id a new chat starts. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
record ChatRequest(@Nullable Long conversationId, @Nullable String message, @Nullable Action action) {

    enum ActionType {
        add, set_quantity, review, confirm,     // the cart and the card
        menu, search,                           // look around
        start_fresh, put_on_plate, reorder, empty, undo,        // the whole cart at once
        track, cancel_order                     // after the order
    }

    /** One dish of a whole cart. */
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record Item(@Nullable String dishId, @Nullable Integer quantity) {}

    /** Each type needs its own part of this; ChatController checks that it is there. */
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Action(@Nullable ActionType type, @Nullable String dishId, @Nullable Integer quantity,
                  @Nullable String confirmationId, @Nullable String restaurantId, @Nullable List<Item> items,
                  @Nullable Map<String, Object> filters, @Nullable String orderId) {

        static Action of(ActionType type) { return new Action(type, null, null, null, null, null, null, null); }

        static Action dish(ActionType type, String dishId, @Nullable Integer quantity) {
            return new Action(type, dishId, quantity, null, null, null, null, null);
        }

        static Action confirm(String confirmationId) {
            return new Action(ActionType.confirm, null, null, confirmationId, null, null, null, null);
        }

        static Action menu(String restaurantId) { return new Action(ActionType.menu, null, null, null, restaurantId, null, null, null); }

        static Action search(Map<String, Object> filters) {
            return new Action(ActionType.search, null, null, null, null, null, filters, null);
        }
    }
}
