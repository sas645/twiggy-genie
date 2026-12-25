package com.twiggy.catalog;

import java.util.List;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** One dish for each guest, all from one restaurant. Nothing is in the cart yet. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record MealPlan(String restaurantId, String restaurantName, String cuisine, double rating, int people,
                       List<PlannedDish> dishes, int total, int etaMinutes, List<String> uncheckedNeeds) {

    /** picked_for names the special needs this dish was chosen for, like "jain". */
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record PlannedDish(String dishId, String name, int quantity, int price, VegType vegType, double rating,
                              List<String> pickedFor) {}
}
