package com.twiggy.cart;

import com.twiggy.catalog.Restaurant;
import com.twiggy.profile.Profile;
import java.util.ArrayList;
import java.util.List;

/** A cart with today's prices and times worked out. The restaurant is null while the cart is empty. */
public record PricedCart(Restaurant restaurant, List<CartLine> lines, int total, int prepMinutes, int travelMinutes) {

    /** Above this many rupees the user has to say yes twice. Exactly 2,000 is still one yes. */
    public static final int HIGH_VALUE_LIMIT = 2000;

    /** What the user should know before ordering. A warning never blocks an order. */
    public enum Warning { OVER_BUDGET, NEEDS_RECONFIRMATION, UNVERIFIED_ALLERGENS }

    static final PricedCart EMPTY = new PricedCart(null, List.of(), 0, 0, 0);

    public boolean isEmpty() { return lines.isEmpty(); }

    /** The slowest dish decides when the food leaves, then comes the way to the door. */
    public int etaMinutes() { return prepMinutes + travelMinutes; }

    public boolean needsSecondYes() { return total > HIGH_VALUE_LIMIT; }

    public List<Warning> warningsFor(Profile profile) {
        List<Warning> warnings = new ArrayList<>();
        if (total > profile.budget()) {
            warnings.add(Warning.OVER_BUDGET);
        }
        if (needsSecondYes()) {
            warnings.add(Warning.NEEDS_RECONFIRMATION);
        }
        if (!isEmpty() && !profile.unverifiedAllergens().isEmpty()) {
            warnings.add(Warning.UNVERIFIED_ALLERGENS);     // we have no data about them, so we can't promise anything
        }
        return warnings;
    }
}
