package com.twiggy.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.twiggy.Golden;
import com.twiggy.profile.Profile;
import com.twiggy.profile.ProfileInput;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/** The 17 searches of the prototype, on the real dataset and without a database. */
class CatalogSearchTest {

    private static final JsonMapper JSON =
            JsonMapper.builder().propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE).build();

    private static CatalogService service;

    @BeforeAll
    static void loadTheDataset() {
        Catalog catalog = new Catalog();
        catalog.load(CatalogFiles.restaurants(), CatalogFiles.dishes());
        service = new CatalogService(catalog);
    }

    static Stream<JsonNode> cases() {
        return Golden.cases("search");
    }

    @ParameterizedTest
    @MethodSource("cases")
    void findsExactlyTheSameDishes(JsonNode c) {
        SearchFilters filters = JSON.treeToValue(c.get("filters"), SearchFilters.class);

        CatalogService.Matches found = service.findMatches(filters, profile(c.get("profile")));

        JsonNode expected = c.get("expected");
        List<String> ids = found.dishes().stream().map(match -> match.dish().id()).sorted().toList();
        assertEquals(Golden.strings(expected.get("matching_dish_ids")), ids);
        Map<String, Integer> hidden = new TreeMap<>();
        expected.get("hidden_by_profile").forEachEntry((reason, count) -> hidden.put(reason, count.asInt()));
        assertEquals(hidden, found.hiddenByProfile());
    }

    @Test
    void theAnswerIsShortAndTheBestComesFirst() {
        Profile profile = new Profile(1L, ProfileInput.EMPTY);      // veg, Bengaluru
        SearchFilters noFilters = new SearchFilters(null, null, null, null, null, null, null, null, null, null, null);

        SearchResult answer = service.search(noFilters, profile);

        assertEquals(5, answer.results().size());
        assertTrue(answer.hasMore());
        double last = 5;
        for (SearchResult.FoundRestaurant restaurant : answer.results()) {
            assertTrue(restaurant.rating() <= last);
            assertTrue(restaurant.dishes().size() <= 5);
            last = restaurant.rating();
        }
    }

    @Test
    void theWordDishesSaysNothing() {
        assertEquals(SearchText.searchWords("paneer"), SearchText.searchWords("some paneer dishes please"));
    }

    private static Profile profile(JsonNode p) {
        return new Profile(1L, new ProfileInput(p.get("diet").asString(), Golden.strings(p.get("allergens")),
                p.get("city").asString(), null, null));
    }
}
