package com.twiggy.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.twiggy.Golden;
import com.twiggy.common.City;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** All 3,000 dishes, for a person in the city centre. When something is wrong, the message shows the first few dishes. */
class EtaTest {

    private static final Map<String, Restaurant> RESTAURANTS =
            CatalogFiles.restaurants().stream().collect(Collectors.toMap(Restaurant::id, Function.identity()));

    @Test
    void distanceIsRightForEveryRestaurant() {
        assertNoneWrong(c -> {
            double expected = c.get("distance_km").asDouble();
            double actual = distance(c);
            return Math.abs(expected - actual) <= 0.00501 ? null : "expected " + expected + " km, got " + actual;
        });
    }

    @Test
    void travelTimeIsRightForEveryDish() {
        assertNoneWrong(c -> {
            int expected = c.get("travel_minutes").asInt();
            int actual = Eta.travelMinutes(distance(c));
            return expected == actual ? null : "expected " + expected + " minutes, got " + actual;
        });
    }

    private static double distance(JsonNode c) {
        City centre = City.read(c.get("city").asString());
        Restaurant restaurant = RESTAURANTS.get(c.get("restaurant_id").asString());
        return Eta.distanceKm(centre.lat(), centre.lng(), restaurant.lat(), restaurant.lng());
    }

    private static void assertNoneWrong(Function<JsonNode, String> check) {
        List<String> wrong = Golden.cases("eta_all_dishes").map(c -> {
            String problem = check.apply(c);
            return problem == null ? null : c.get("dish_id").asString() + ": " + problem;
        }).filter(problem -> problem != null).toList();
        assertEquals(List.of(), wrong.stream().limit(3).toList(), wrong.size() + " of 3000 are wrong");
    }
}
