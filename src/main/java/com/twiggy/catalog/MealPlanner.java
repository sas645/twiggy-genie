package com.twiggy.catalog;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import com.twiggy.profile.FoodNeed;
import com.twiggy.profile.Profile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * "Dinner for 4 under 1200, one is Jain": finds the one restaurant that can feed everybody, and a dish for each. An AI is
 * bad at this kind of adding up, a loop isn't.
 */
@Service
public class MealPlanner {

    private static final int MOST_PEOPLE = 50;
    private static final int MOST_DIFFERENT_DISHES = 4;

    /** What someone asks for. for_one has one entry per guest with a special need; for_everyone counts for all of them. */
    public record Wish(int people, @Nullable Integer maxTotal, @Nullable List<String> forOne, @Nullable List<String> forEveryone,
                       @Nullable String cuisine, @Nullable Integer maxEtaMinutes) {}

    /** One person at the table: the need, if any, and every dish that is fine for them. */
    private record Guest(@Nullable FoodNeed need, List<Dish> dishes) {
        int cheapest() { return dishes.stream().mapToInt(Dish::price).min().orElseThrow(); }
    }

    private record Table(Restaurant restaurant, Map<Dish, List<Guest>> dishes, int travelMinutes) {
        int total() { return dishes.entrySet().stream().mapToInt(entry -> entry.getKey().price() * entry.getValue().size()).sum(); }

        double score() {
            return restaurant.rating() + dishes.entrySet().stream()
                    .flatMap(entry -> entry.getValue().stream().map(guest -> entry.getKey().rating()))
                    .mapToDouble(Double::doubleValue).average().orElse(0);
        }
    }

    private final Catalog catalog;

    MealPlanner(Catalog catalog) {
        this.catalog = catalog;
    }

    public MealPlan plan(Wish wish, Profile profile) {
        List<FoodNeed> forOne = read(wish.forOne()), forEveryone = read(wish.forEveryone());
        if (wish.people() < 1 || wish.people() > MOST_PEOPLE || forOne.size() > wish.people()) {
            throw new Refusal(RefusalCode.INVALID_PEOPLE, "A meal can't be planned for " + wish.people() + " people with "
                    + forOne.size() + " special needs.");
        }
        int most = wish.maxTotal() == null ? Integer.MAX_VALUE : wish.maxTotal();
        Optional<String> cuisine = Cuisines.read(wish.cuisine());
        List<Table> tables = new ArrayList<>();
        int leastTotal = Integer.MAX_VALUE;

        for (Restaurant restaurant : catalog.restaurants()) {
            boolean wanted = cuisine.isPresent() ? cuisine.get().equals(restaurant.cuisine())
                    : !restaurant.cuisine().equals("Desserts");         // nobody means sweets when they say dinner
            if (restaurant.city() != profile.city() || !restaurant.isOpen() || !wanted) {
                continue;
            }
            int travel = Eta.travelMinutes(Eta.distanceKm(profile.lat(), profile.lng(), restaurant.lat(), restaurant.lng()));
            List<Dish> menu = catalog.menu(restaurant.id()).stream()
                    .filter(dish -> DishSafety.conflicts(profile, dish).isEmpty())
                    .filter(dish -> forEveryone.stream().allMatch(need -> DishSafety.conflicts(need.rules(), dish).isEmpty()))
                    .filter(dish -> wish.maxEtaMinutes() == null || dish.prepMinutes() + travel <= wish.maxEtaMinutes())
                    .toList();
            List<Guest> guests = guests(wish.people(), forOne, menu);
            if (guests.stream().anyMatch(guest -> guest.dishes().isEmpty())) {
                continue;
            }
            int least = guests.stream().mapToInt(Guest::cheapest).sum();
            leastTotal = Math.min(leastTotal, least);
            if (least <= most) {
                tables.add(new Table(restaurant, choose(guests, most), travel));
            }
        }

        Table best = tables.stream().max(Comparator.comparingDouble(Table::score)
                .thenComparing(table -> table.restaurant().id(), Comparator.reverseOrder())).orElse(null);
        if (best == null) {
            throw leastTotal == Integer.MAX_VALUE
                    ? new Refusal(RefusalCode.NO_MEAL_PLAN, "No open restaurant in " + profile.city() + " has a dish for everyone.")
                    : new Refusal(RefusalCode.NO_MEAL_PLAN, "₹" + most + " isn't enough for " + wish.people() + ". The least is ₹"
                            + leastTotal + ".", Map.of("least_total", leastTotal));
        }
        return describe(best, wish.people(), forOne, forEveryone);
    }

    private static List<Guest> guests(int people, List<FoodNeed> forOne, List<Dish> menu) {
        List<Guest> guests = new ArrayList<>();
        for (int i = 0; i < people; i++) {      // guests with a need come first, as long as there is money for a choice
            FoodNeed need = i < forOne.size() ? forOne.get(i) : null;
            guests.add(new Guest(need, need == null ? menu
                    : menu.stream().filter(dish -> DishSafety.conflicts(need.rules(), dish).isEmpty()).toList()));
        }
        return guests;
    }

    /**
     * Everyone gets the best-rated dish that still leaves enough for the cheapest dish of all who come after. So the total
     * never goes above the limit. Food nobody has yet comes first, until there are four different dishes.
     */
    private static Map<Dish, List<Guest>> choose(List<Guest> guests, int most) {
        Map<Dish, List<Guest>> chosen = new LinkedHashMap<>();
        int left = most;
        int keepForOthers = guests.stream().mapToInt(Guest::cheapest).sum();
        for (Guest guest : guests) {
            keepForOthers -= guest.cheapest();
            int canSpend = left - keepForOthers;
            List<Dish> possible = guest.dishes().stream().filter(dish -> dish.price() <= canSpend).toList();
            List<Dish> again = possible.stream().filter(chosen::containsKey).toList();
            Dish dish = (chosen.size() >= MOST_DIFFERENT_DISHES && !again.isEmpty() ? again : possible).stream()
                    .min(Comparator.comparingLong((Dish each) -> servingsLike(each, chosen))
                            .thenComparing(Dish::rating, Comparator.reverseOrder())
                            .thenComparing(Dish::price).thenComparing(Dish::id))
                    .orElseThrow();
            chosen.computeIfAbsent(dish, nobodyYet -> new ArrayList<>()).add(guest);
            left -= dish.price();
        }
        return chosen;
    }

    /** "Masala Dosa (Large)" and "Masala Dosa" are the same food, and so is a second Medu Vada. */
    private static long servingsLike(Dish dish, Map<Dish, List<Guest>> chosen) {
        return chosen.entrySet().stream().filter(entry -> plainName(entry.getKey()).equals(plainName(dish)))
                .mapToLong(entry -> entry.getValue().size()).sum();
    }

    private static String plainName(Dish dish) { return dish.name().replaceAll("\\s*\\(.*", ""); }

    private static MealPlan describe(Table table, int people, List<FoodNeed> forOne, List<FoodNeed> forEveryone) {
        List<MealPlan.PlannedDish> dishes = table.dishes().entrySet().stream().map(entry -> {
            Dish dish = entry.getKey();
            List<String> pickedFor = entry.getValue().stream().filter(guest -> guest.need() != null)
                    .map(guest -> guest.need().text()).toList();
            return new MealPlan.PlannedDish(dish.id(), dish.name(), entry.getValue().size(), dish.price(), dish.vegType(),
                    dish.rating(), pickedFor);
        }).toList();
        int prep = table.dishes().keySet().stream().mapToInt(Dish::prepMinutes).max().orElseThrow();
        List<String> unchecked = new ArrayList<>();
        forOne.forEach(need -> unchecked.addAll(need.unverified()));
        forEveryone.forEach(need -> unchecked.addAll(need.unverified()));
        Restaurant restaurant = table.restaurant();
        return new MealPlan(restaurant.id(), restaurant.name(), restaurant.cuisine(), restaurant.rating(), people, dishes,
                table.total(), prep + table.travelMinutes(), unchecked);
    }

    private static List<FoodNeed> read(@Nullable List<String> needs) {
        return needs == null ? List.of() : needs.stream().filter(need -> need != null && !need.isBlank()).map(FoodNeed::read).toList();
    }
}
