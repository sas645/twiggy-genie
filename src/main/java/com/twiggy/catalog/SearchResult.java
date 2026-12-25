package com.twiggy.catalog;

import com.twiggy.common.Allergen;
import com.twiggy.common.City;
import com.twiggy.profile.Diet;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * The answer to a search: a few restaurants with their best dishes, how many dishes match, and what the profile hid. When
 * nothing matches, closest names each limit that is in the way and the value that would find something.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SearchResult(List<FoundRestaurant> results, int totalMatches, boolean hasMore,
                           Map<String, Integer> hiddenByProfile, ProfileFilters appliedProfileFilters, List<Closest> closest) {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record FoundRestaurant(String restaurantId, String name, String cuisine, double rating, boolean isOpen,
                                  String openHours, double distanceKm, int travelMinutes, List<FoundDish> dishes,
                                  int moreDishes) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record FoundDish(String dishId, String name, int price, VegType vegType, boolean jainFriendly, int spiceLevel,
                            List<Allergen> allergens, double rating, int prepMinutes, int etaMinutes) {}

    public record ProfileFilters(City city, Diet diet, List<Allergen> allergens) {}

    /** "With max_eta_minutes 38 instead, and everything else as asked, there is something." */
    public record Closest(String argument, int value) {}
}
