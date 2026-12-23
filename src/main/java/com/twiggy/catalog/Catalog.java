package com.twiggy.catalog;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** All restaurants and dishes, kept in memory: 3,000 dishes are small, and a search never waits for the database. */
@Component
public class Catalog {

    private record Content(Map<String, Restaurant> restaurants, Map<String, Dish> dishes, Map<String, List<Dish>> menus) {}

    private volatile Content content;       // empty until CatalogLoader is done; volatile, so every thread sees the change

    void load(List<Restaurant> restaurants, List<Dish> dishes) {
        content = new Content(
                restaurants.stream().collect(Collectors.toMap(Restaurant::id, Function.identity(), (a, b) -> a, LinkedHashMap::new)),
                dishes.stream().collect(Collectors.toMap(Dish::id, Function.identity())),
                dishes.stream().collect(Collectors.groupingBy(Dish::restaurantId)));
    }

    public boolean isLoaded() {
        return content != null;
    }

    public Collection<Restaurant> restaurants() {
        return loaded().restaurants().values();
    }

    public Optional<Restaurant> restaurant(String id) {
        return Optional.ofNullable(loaded().restaurants().get(id));
    }

    public Optional<Dish> dish(String id) {
        return Optional.ofNullable(loaded().dishes().get(id));
    }

    public List<Dish> menu(String restaurantId) {
        return loaded().menus().getOrDefault(restaurantId, List.of());
    }

    private Content loaded() {
        if (content == null) {
            throw new IllegalStateException("The dishes aren't loaded yet");     // better than "nothing found"
        }
        return content;
    }
}
