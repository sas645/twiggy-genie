package com.twiggy.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.catalog.MealPlan.PlannedDish;
import com.twiggy.catalog.MealPlanner.Wish;
import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import com.twiggy.profile.FoodNeed;
import com.twiggy.profile.Profile;
import com.twiggy.profile.ProfileInput;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Plans on the real dataset. Every plan is checked by adding it up again, not by comparing it with a stored answer. */
class MealPlannerTest {

    private static final Catalog CATALOG = new Catalog();
    private static MealPlanner planner;

    @BeforeAll
    static void loadTheDataset() {
        CATALOG.load(CatalogFiles.restaurants(), CatalogFiles.dishes());
        planner = new MealPlanner(CATALOG);
    }

    @ParameterizedTest
    @CsvSource({"nonveg,Bengaluru", "veg,Bengaluru", "jain,Pune", "eggetarian,Delhi", "nonveg,Mumbai", "veg,Hyderabad"})
    void everyPlanKeepsAllThePromises(String diet, String city) {
        Profile host = profile(diet, city, List.of("peanut"));
        for (int people = 1; people <= 12; people++) {
            int most = people * 320;
            MealPlan plan = planner.plan(new Wish(people, most, List.of("jain"), List.of("no soy"), null, null), host);

            assertThat(plan.dishes().stream().mapToInt(PlannedDish::quantity).sum()).isEqualTo(people);
            assertThat(plan.dishes().stream().mapToInt(dish -> dish.quantity() * dish.price()).sum())
                    .isEqualTo(plan.total()).isLessThanOrEqualTo(most);
            for (PlannedDish planned : plan.dishes()) {
                Dish dish = CATALOG.dish(planned.dishId()).orElseThrow();
                assertThat(dish.restaurantId()).isEqualTo(plan.restaurantId());
                assertThat(DishSafety.conflicts(host, dish)).isEmpty();
                assertThat(DishSafety.conflicts(FoodNeed.read("no soy").rules(), dish)).isEmpty();
                if (!planned.pickedFor().isEmpty()) {
                    assertThat(dish.jainFriendly()).as("the guest who is Jain").isTrue();
                }
            }
            assertThat(plan.dishes().stream().flatMap(dish -> dish.pickedFor().stream())).containsExactly("jain");
        }
    }

    @Test
    void theLeastTotalThatIsNamedReallyWorks() {
        Profile host = profile("veg", "Bengaluru", List.of());
        Refusal tooLittle = refusal(new Wish(4, 100, null, null, null, null), host);
        assertThat(tooLittle.code()).isEqualTo(RefusalCode.NO_MEAL_PLAN);
        int least = (int) tooLittle.details().get("least_total");

        assertThat(planner.plan(new Wish(4, least, null, null, null, null), host).total()).isEqualTo(least);
        refusal(new Wish(4, least - 1, null, null, null, null), host);
    }

    @Test
    void impossibleWishesAreRefused() {
        Profile host = profile("veg", "Bengaluru", List.of());
        assertThat(refusal(new Wish(0, null, null, null, null, null), host).code()).isEqualTo(RefusalCode.INVALID_PEOPLE);
        assertThat(refusal(new Wish(1, null, List.of("jain", "vegan"), null, null, null), host).code())
                .isEqualTo(RefusalCode.INVALID_PEOPLE);
        assertThat(refusal(new Wish(2, null, null, null, null, 1), host).code()).isEqualTo(RefusalCode.NO_MEAL_PLAN);
    }

    @Test
    void aNeedWithoutDataIsReported() {
        MealPlan plan = planner.plan(new Wish(2, null, List.of("allergic to mustard"), null, null, null),
                profile("veg", "Bengaluru", List.of()));
        assertThat(plan.uncheckedNeeds()).containsExactly("mustard");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            jain                       | jain   | []
            a vegan friend             | veg    | [dairy, egg]
            no peanut                  | nonveg | [peanut]
            veg, no tree_nut           | veg    | [tree_nut]
            non-veg, allergic to milk  | nonveg | [dairy]
            eats everything            | nonveg | []
            """)
    void readsWhatAGuestCantEat(String text, String diet, String allergens) {
        FoodNeed need = FoodNeed.read(text);
        assertThat(need.rules().diet()).hasToString(diet);
        assertThat(need.rules().allergens()).hasToString(allergens);
        assertThat(need.unverified()).isEmpty();
    }

    private static Refusal refusal(Wish wish, Profile host) {
        try {
            planner.plan(wish, host);
        } catch (Refusal refusal) {
            return refusal;
        }
        throw new AssertionError("This wish should have been refused: " + wish);
    }

    private static Profile profile(String diet, String city, List<String> allergens) {
        return new Profile(1L, new ProfileInput(diet, allergens, city, null, null));
    }
}
