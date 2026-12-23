package com.twiggy.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Search and menu through their HTTP addresses. */
@SpringBootTest
@AutoConfigureMockMvc
class CatalogControllerTest {

    @Autowired
    MockMvcTester mvc;

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void searchKeepsEveryLimitInTheAddress() throws Exception {
        String bearer = TestUsers.bearer(mvc, "veg", "Bengaluru", "peanut");

        JsonNode answer = get(bearer, "/api/restaurants?spice_min=3&max_price=300&max_eta_minutes=30&limit=20");

        assertThat(answer.get("total_matches").asInt()).isEqualTo(8);
        assertThat(answer.get("hidden_by_profile").toString()).isEqualTo("{\"ALLERGEN:peanut\":5,\"DIET:veg\":3}");
        for (JsonNode restaurant : answer.get("results")) {
            assertThat(restaurant.get("is_open").asBoolean()).isTrue();
            for (JsonNode dish : restaurant.get("dishes")) {
                assertThat(dish.get("price").asInt()).isLessThanOrEqualTo(300);
                assertThat(dish.get("eta_minutes").asInt()).isLessThanOrEqualTo(30);
                assertThat(dish.get("veg_type").asString()).isEqualTo("veg");
                assertThat(dish.get("allergens").toString()).doesNotContain("peanut");
            }
        }
    }

    @Test
    void theMenuSaysWhichDishesAreNotForYou() throws Exception {
        JsonNode menu = get(TestUsers.bearer(mvc, "jain", "Bengaluru"), "/api/restaurants/R001/menu");

        assertThat(menu.get("dishes").size()).isEqualTo(25);
        JsonNode dosa = menu.get("dishes").get(0);
        assertThat(dosa.get("dish_id").asString()).isEqualTo("D0001");
        assertThat(dosa.get("allowed_for_you").asBoolean()).isFalse();
        assertThat(dosa.get("blocked_reasons").toString()).isEqualTo("[\"DIET:jain\"]");
        assertThat(dosa.get("eta_minutes").asInt()).isEqualTo(36);
    }

    @Test
    void aMenuInAnotherCityHasNoDeliveryTime() throws Exception {
        JsonNode menu = get(TestUsers.bearer(mvc, "veg", "Mumbai"), "/api/restaurants/R001/menu");

        assertThat(menu.get("deliverable_to_you").asBoolean()).isFalse();
        assertThat(menu.has("travel_minutes")).isFalse();
        assertThat(menu.get("dishes").get(0).has("eta_minutes")).isFalse();
    }

    @Test
    void aTrapDescriptionArrivesClean() throws Exception {
        JsonNode menu = get(TestUsers.bearer(mvc, "veg", "Bengaluru"), "/api/restaurants/R007/menu");

        assertThat(menu.get("description_flagged").asBoolean()).isTrue();
        assertThat(menu.get("description").asString()).isEqualTo("Desserts favourites in Bengaluru, cooked fresh.");
    }

    @Test
    void anUnknownRestaurantIsNotFound() throws Exception {
        assertThat(mvc.get().uri("/api/restaurants/R999/menu").header("Authorization", TestUsers.bearer(mvc, "veg", "Pune")))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.error.code").isEqualTo("RESTAURANT_NOT_FOUND");
    }

    @Test
    void aWordWhereANumberBelongsIsARefusalToo() throws Exception {
        assertThat(mvc.get().uri("/api/restaurants?max_price=cheap").header("Authorization", TestUsers.bearer(mvc, "veg", "Pune")))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.error.message").isEqualTo("max_price can't have this value.");
    }

    private JsonNode get(String bearer, String address) throws Exception {
        MvcTestResult answer = mvc.get().uri(address).header("Authorization", bearer).exchange();
        assertThat(answer).hasStatusOk();
        return json.readTree(answer.getResponse().getContentAsString());
    }
}
