package com.twiggy.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.twiggy.Golden;
import com.twiggy.profile.Profile;
import com.twiggy.profile.ProfileInput;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;

/** 336 combinations of diet, allergens and dish. */
class DishSafetyTest {

    private static final Map<String, Dish> DISHES =
            CatalogFiles.dishes().stream().collect(Collectors.toMap(Dish::id, Function.identity()));

    static Stream<JsonNode> cases() {
        return Golden.cases("dish_safety");
    }

    @ParameterizedTest
    @MethodSource("cases")
    void matchesGolden(JsonNode c) {
        Profile profile = new Profile(1L, new ProfileInput(
                c.get("diet").asString(), Golden.strings(c.get("allergens")), "Bengaluru", null, null));
        Dish dish = DISHES.get(c.get("dish_id").asString());

        assertEquals(Golden.strings(c.get("reasons")), DishSafety.conflicts(profile, dish));
    }
}
