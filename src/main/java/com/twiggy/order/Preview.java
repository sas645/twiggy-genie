package com.twiggy.order;

import com.twiggy.cart.CartLine;
import com.twiggy.cart.PricedCart;
import com.twiggy.profile.Profile;
import java.util.List;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** Everything the user should see before saying yes, and the id that carries this yes to place_order. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record Preview(String confirmationId, long expiresInSeconds, String restaurantId, String restaurantName,
                      List<CartLine> items, int total, int etaMinutes, String deliveryAddress,
                      List<PricedCart.Warning> warnings, boolean needsReconfirmation, String nextStep) {

    private static final String ONE_YES = "Nothing is ordered yet. Show the user this preview and wait for their yes, then "
            + "call place_order with this confirmation_id.";
    private static final String TWO_YESES = ONE_YES + " The total is above ₹2,000, so that call will answer "
            + "RECONFIRMATION_REQUIRED: ask the user once more, then call it again with the token.";

    static Preview of(String confirmationId, long expiresInSeconds, PricedCart cart, Profile profile) {
        return new Preview(confirmationId, expiresInSeconds, cart.restaurant().id(), cart.restaurant().name(), cart.lines(),
                cart.total(), cart.etaMinutes(), profile.address(), cart.warningsFor(profile), cart.needsSecondYes(),
                cart.needsSecondYes() ? TWO_YESES : ONE_YES);
    }
}
