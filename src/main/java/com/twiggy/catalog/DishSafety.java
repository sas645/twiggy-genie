package com.twiggy.catalog;

import com.twiggy.common.Allergen;
import com.twiggy.profile.Diet;
import com.twiggy.profile.Profile;
import java.util.ArrayList;
import java.util.List;

/** May this person eat this dish? Search, menu, cart and orders all ask here, so the answer is the same everywhere. */
public final class DishSafety {

    /** The reasons against a dish, allergens first: [ALLERGEN:peanut, DIET:veg]. An empty list means the dish is fine. */
    public static List<String> conflicts(Profile profile, Dish dish) {
        List<String> reasons = new ArrayList<>();
        for (Allergen allergen : dish.allergens()) {
            if (profile.allergens().contains(allergen)) {
                reasons.add("ALLERGEN:" + allergen);
            }
        }
        if (!fits(profile.diet(), dish)) {
            reasons.add("DIET:" + profile.diet());
        }
        return reasons;
    }

    private static boolean fits(Diet diet, Dish dish) {
        return switch (diet) {
            case veg -> dish.vegType() == VegType.veg;
            case jain -> dish.vegType() == VegType.veg && dish.jainFriendly();
            case eggetarian -> dish.vegType() != VegType.nonveg;
            case nonveg -> true;
        };
    }

    private DishSafety() {}
}
