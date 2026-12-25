package com.twiggy.catalog;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import com.twiggy.profile.Profile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Search and menus. The website and the AI assistants both end up here, so both get the same answer. */
@Service
public class CatalogService {

    private static final int DISHES_SHOWN = 5;
    private static final int RESTAURANTS_SHOWN = 5;
    private static final int MOST_RESTAURANTS = 20;

    /** One dish that fits, with its restaurant and the way there. */
    record Match(Restaurant restaurant, Dish dish, double distanceKm, int travelMinutes) {

        int etaMinutes() { return dish.prepMinutes() + travelMinutes; }
    }

    /** Everything a search finds, before it is cut down to a short answer. */
    record Matches(List<Match> dishes, Map<String, Integer> hiddenByProfile) {}

    private final Catalog catalog;

    CatalogService(Catalog catalog) {
        this.catalog = catalog;
    }

    /** A short answer on purpose: an AI assistant pays for every word, and reads it again at each later step. */
    public SearchResult search(SearchFilters filters, Profile profile) {
        Matches found = findMatches(filters, profile);
        Map<Restaurant, List<Match>> byRestaurant = found.dishes().stream().collect(Collectors.groupingBy(Match::restaurant));

        List<Restaurant> best = byRestaurant.keySet().stream()
                .sorted(Comparator.comparingDouble(Restaurant::rating).reversed()
                        .thenComparing(restaurant -> fastest(byRestaurant.get(restaurant)))
                        .thenComparing(Restaurant::id))
                .toList();
        int limit = filters.limit() == null ? RESTAURANTS_SHOWN : Math.clamp(filters.limit(), 1, MOST_RESTAURANTS);

        return new SearchResult(
                best.stream().limit(limit).map(restaurant -> describe(restaurant, byRestaurant.get(restaurant))).toList(),
                found.dishes().size(),
                best.size() > limit,
                found.hiddenByProfile(),
                new SearchResult.ProfileFilters(profile.city(), profile.diet(), List.copyOf(profile.allergens())),
                found.dishes().isEmpty() ? closest(filters, profile) : List.of());
    }

    /** Leaves out one limit at a time and looks how far it would have to move. "Nothing" alone would be a dead end. */
    private List<SearchResult.Closest> closest(SearchFilters filters, Profile profile) {
        List<SearchResult.Closest> closest = new ArrayList<>();
        if (filters.maxEtaMinutes() != null) {
            findMatches(filters.withoutTime(), profile).dishes().stream().mapToInt(Match::etaMinutes).min()
                    .ifPresent(minutes -> closest.add(new SearchResult.Closest("max_eta_minutes", minutes)));
        }
        if (filters.maxPrice() != null) {
            findMatches(filters.withoutPrice(), profile).dishes().stream().mapToInt(match -> match.dish().price()).min()
                    .ifPresent(price -> closest.add(new SearchResult.Closest("max_price", price)));
        }
        if (filters.spiceMin() != null) {
            findMatches(filters.withoutSpiceMin(), profile).dishes().stream().mapToInt(match -> match.dish().spiceLevel()).max()
                    .ifPresent(spice -> closest.add(new SearchResult.Closest("spice_min", spice)));
        }
        return closest;
    }

    /** Every dish that fits the filters and the person. What only the profile rules out is counted by its first reason. */
    Matches findMatches(SearchFilters filters, Profile profile) {
        Optional<String> cuisine = Cuisines.read(filters.cuisine());
        Set<String> query = SearchText.searchWords(filters.query());
        if (cuisine.isEmpty()) {
            query.addAll(SearchText.searchWords(filters.cuisine()));
        }

        List<Match> matches = new ArrayList<>();
        Map<String, Integer> hidden = new TreeMap<>();
        for (Restaurant restaurant : catalog.restaurants()) {
            if (!fits(restaurant, cuisine, filters, profile)) {
                continue;
            }
            double distance = Eta.distanceKm(profile.lat(), profile.lng(), restaurant.lat(), restaurant.lng());
            int travel = Eta.travelMinutes(distance);
            for (Dish dish : catalog.menu(restaurant.id())) {
                Match match = new Match(restaurant, dish, distance, travel);
                if (!hasWords(query, dish, restaurant) || !filters.allow(dish, match.etaMinutes())) {
                    continue;
                }
                List<String> conflicts = DishSafety.conflicts(profile, dish);
                if (conflicts.isEmpty()) {
                    matches.add(match);
                } else {
                    hidden.merge(conflicts.getFirst(), 1, Integer::sum);
                }
            }
        }
        return new Matches(matches, hidden);
    }

    public Menu menu(String restaurantId, Profile profile) {
        Restaurant restaurant = catalog.restaurant(restaurantId).orElseThrow(() ->
                new Refusal(RefusalCode.RESTAURANT_NOT_FOUND, "There is no restaurant " + restaurantId + "."));
        boolean inYourCity = restaurant.city() == profile.city();
        double distance = Eta.distanceKm(profile.lat(), profile.lng(), restaurant.lat(), restaurant.lng());
        int travel = Eta.travelMinutes(distance);

        List<Menu.MenuDish> dishes = catalog.menu(restaurantId).stream().map(dish -> {
            List<String> conflicts = DishSafety.conflicts(profile, dish);
            return new Menu.MenuDish(dish.id(), dish.name(), dish.price(), dish.vegType(), dish.jainFriendly(),
                    dish.spiceLevel(), List.copyOf(dish.allergens()), dish.rating(), dish.prepMinutes(),
                    inYourCity ? dish.prepMinutes() + travel : null, conflicts.isEmpty(), conflicts);
        }).toList();

        return new Menu(restaurant.id(), restaurant.name(), restaurant.cuisine(), restaurant.description(),
                restaurant.descriptionFlagged(), restaurant.rating(), restaurant.isOpen(), restaurant.openHours(), inYourCity,
                inYourCity ? round(distance) : null, inYourCity ? travel : null, dishes);
    }

    private static boolean fits(Restaurant restaurant, Optional<String> cuisine, SearchFilters filters, Profile profile) {
        return restaurant.city() == profile.city()
                && (restaurant.isOpen() || Boolean.TRUE.equals(filters.includeClosed()))
                && (cuisine.isEmpty() || cuisine.get().equals(restaurant.cuisine()))
                && (filters.minRating() == null || restaurant.rating() >= filters.minRating())
                && SearchText.words(restaurant.name()).containsAll(SearchText.searchWords(filters.restaurantName()));
    }

    /**
     * All words in the dish's name, or all in the cuisine, never some here and some there. The restaurant's name doesn't
     * count: names are random, and "Biryani Hub 96" sells seafood.
     */
    private static boolean hasWords(Set<String> query, Dish dish, Restaurant restaurant) {
        return SearchText.words(dish.name()).containsAll(query) || SearchText.words(restaurant.cuisine()).containsAll(query);
    }

    private static SearchResult.FoundRestaurant describe(Restaurant restaurant, List<Match> matches) {
        List<SearchResult.FoundDish> dishes = matches.stream()
                .sorted(Comparator.comparingDouble((Match match) -> match.dish().rating()).reversed()
                        .thenComparing(match -> match.dish().price())
                        .thenComparing(match -> match.dish().id()))
                .limit(DISHES_SHOWN)
                .map(CatalogService::describe)
                .toList();
        Match any = matches.getFirst();     // the way there is the same for all of them
        return new SearchResult.FoundRestaurant(restaurant.id(), restaurant.name(), restaurant.cuisine(), restaurant.rating(),
                restaurant.isOpen(), restaurant.openHours(), round(any.distanceKm()), any.travelMinutes(), dishes,
                matches.size() - dishes.size());
    }

    private static SearchResult.FoundDish describe(Match match) {
        Dish dish = match.dish();
        return new SearchResult.FoundDish(dish.id(), dish.name(), dish.price(), dish.vegType(), dish.jainFriendly(),
                dish.spiceLevel(), List.copyOf(dish.allergens()), dish.rating(), dish.prepMinutes(), match.etaMinutes());
    }

    private static int fastest(List<Match> matches) {
        return matches.stream().mapToInt(Match::etaMinutes).min().orElseThrow();
    }

    private static double round(double km) {
        return Math.round(km * 100) / 100.0;
    }
}
