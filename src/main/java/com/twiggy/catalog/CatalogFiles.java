package com.twiggy.catalog;

import com.twiggy.common.Allergen;
import com.twiggy.common.City;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;
import tools.jackson.databind.json.JsonMapper;

/** Reads the dataset: data/restaurants.json and data/dishes.json. */
final class CatalogFiles {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)   // restaurantId is restaurant_id in the file
    record DishRow(String id, String restaurantId, String name, VegType vegType, boolean jainFriendly, int spiceLevel,
                   List<Allergen> allergens, int price, int prepMinutes, BigDecimal rating) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record RestaurantRow(String id, String name, City city, String cuisine, String description, double lat, double lng,
                         BigDecimal rating, String openHours, boolean isOpen, int priceBand) {}

    private static final JsonMapper JSON = JsonMapper.builder().build();

    static List<Restaurant> restaurants() {
        RestaurantRow[] rows = JSON.readValue(Path.of("data/restaurants.json").toFile(), RestaurantRow[].class);
        return Stream.of(rows).map(Restaurant::new).toList();
    }

    static List<Dish> dishes() {
        DishRow[] rows = JSON.readValue(Path.of("data/dishes.json").toFile(), DishRow[].class);
        return Stream.of(rows).map(Dish::new).toList();
    }

    private CatalogFiles() {}
}
