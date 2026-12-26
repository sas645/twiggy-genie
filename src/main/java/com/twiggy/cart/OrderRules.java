package com.twiggy.cart;

import com.twiggy.catalog.Dish;
import com.twiggy.catalog.DishSafety;
import com.twiggy.catalog.Restaurant;
import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import com.twiggy.profile.Profile;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** May this person order this dish now? Adding, previewing and placing all ask here, so nobody finds a way around it. */
public final class OrderRules {

    private static final String ALLERGEN = "ALLERGEN:";

    static void check(Profile profile, Restaurant restaurant, Dish dish) {
        if (!restaurant.isOpen()) {
            throw new Refusal(RefusalCode.RESTAURANT_CLOSED, restaurant.name() + " is closed.");
        }
        if (restaurant.city() != profile.city()) {
            throw new Refusal(RefusalCode.OUT_OF_DELIVERY_AREA,
                    restaurant.name() + " is in " + restaurant.city() + ", the delivery address is in " + profile.city() + ".");
        }
        checkFood(profile, dish);
    }

    /** Only the dish against one person's allergies and diet. In a group order it is asked for the friend as well. */
    public static void checkFood(Profile profile, Dish dish) {
        List<String> reasons = DishSafety.conflicts(profile, dish);
        String allergens = reasons.stream().filter(reason -> reason.startsWith(ALLERGEN))
                .map(reason -> reason.substring(ALLERGEN.length()).replace('_', ' '))
                .collect(Collectors.joining(" and "));
        if (!allergens.isEmpty()) {
            throw new Refusal(RefusalCode.ALLERGEN_CONFLICT, dish.name() + " contains " + allergens + ".",
                    Map.of("reasons", reasons));
        }
        if (!reasons.isEmpty()) {
            throw new Refusal(RefusalCode.DIET_CONFLICT, dish.name() + " doesn't fit this diet: " + profile.diet() + ".",
                    Map.of("reasons", reasons));
        }
    }

    private OrderRules() {}
}
