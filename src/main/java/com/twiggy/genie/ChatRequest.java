package com.twiggy.genie;

import org.jspecify.annotations.Nullable;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** Something typed, or a button. Without a conversation_id a new chat starts. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
record ChatRequest(@Nullable Long conversationId, @Nullable String message, @Nullable Action action) {

    enum ActionType { add, set_quantity, review, confirm }

    /** add and set_quantity need a dish and a number, confirm needs the confirmation id of the card. */
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record Action(@Nullable ActionType type, @Nullable String dishId, @Nullable Integer quantity,
                  @Nullable String confirmationId) {}
}
