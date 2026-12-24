package com.twiggy.cart;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.twiggy.profile.Profile;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** The cart as the website and the AI assistants see it. An empty cart has no restaurant and no time. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CartView(@Nullable String restaurantId, @Nullable String restaurantName, List<CartLine> items, int subtotal,
                       int total, @Nullable Integer etaMinutes, int budget, List<PricedCart.Warning> warnings) {

    static CartView of(PricedCart cart, Profile profile) {
        boolean empty = cart.isEmpty();
        return new CartView(empty ? null : cart.restaurant().id(), empty ? null : cart.restaurant().name(), cart.lines(),
                cart.total(), cart.total(), empty ? null : cart.etaMinutes(), profile.budget(), cart.warningsFor(profile));
    }
}
