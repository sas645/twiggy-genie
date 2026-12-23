package com.twiggy.catalog;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.twiggy.common.Allergen;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** One restaurant with all its dishes. Distance and times are left out when it is in another city. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Menu(String restaurantId, String name, String cuisine, String description, boolean descriptionFlagged,
                   double rating, boolean isOpen, String openHours, boolean deliverableToYou, @Nullable Double distanceKm,
                   @Nullable Integer travelMinutes, List<MenuDish> dishes) {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record MenuDish(String dishId, String name, int price, VegType vegType, boolean jainFriendly, int spiceLevel,
                           List<Allergen> allergens, double rating, int prepMinutes, @Nullable Integer etaMinutes,
                           boolean allowedForYou, List<String> blockedReasons) {}
}
