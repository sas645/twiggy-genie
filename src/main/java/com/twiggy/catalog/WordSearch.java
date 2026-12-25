package com.twiggy.catalog;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Turns a message into a search without any AI, for the hours when the free AI answers are used up. */
@Component
public class WordSearch {

    private static final Pattern MINUTES = Pattern.compile("(\\d{1,3})\\s*min");
    private static final Pattern NOT_WANTED = Pattern.compile("\\b(no|not|without|avoid|allergic to|allergy to)\\s+\\p{L}+");
    private static final Set<String> MILD = Set.of("mild", "halka");
    private static final Set<String> SPICY = Set.of("spicy", "hot", "teekha", "chatpata");
    private static final List<String> SWEET = List.of("sweet", "dessert", "meetha");

    private final Catalog catalog;

    WordSearch(Catalog catalog) {
        this.catalog = catalog;
    }

    /** The arguments for search_restaurants, or an empty map when the message says nothing about food. */
    public Map<String, Object> read(String message) {
        Set<String> words = SearchText.words(NOT_WANTED.matcher(message.toLowerCase(Locale.ROOT)).replaceAll(" "));
        Map<String, Object> filters = new LinkedHashMap<>();

        Set<String> dishWords = bestDishWords(words);
        if (!dishWords.isEmpty()) {
            filters.put("query", String.join(" ", dishWords));
        } else if (SWEET.stream().anyMatch(words::contains)) {
            filters.put("cuisine", "Desserts");
        } else {
            for (String cuisine : List.of("South Indian", "North Indian", "Street Food", "Chinese", "Seafood", "Healthy")) {
                if (words.containsAll(SearchText.words(cuisine))) {
                    filters.put("cuisine", cuisine);
                }
            }
        }
        if (words.stream().anyMatch(MILD::contains)) {
            filters.put("spice_max", 1);
        } else if (words.stream().anyMatch(SPICY::contains)) {
            filters.put("spice_min", 3);
        }
        Matcher minutes = MINUTES.matcher(message);
        if (minutes.find()) {
            filters.put("max_eta_minutes", Integer.valueOf(minutes.group(1)));
        }
        return filters;
    }

    /** The largest part of the message that is found in the name of one dish: "a paneer biryani please" is both words. */
    private Set<String> bestDishWords(Set<String> words) {
        Set<String> best = Set.of();
        for (Restaurant restaurant : catalog.restaurants()) {
            for (Dish dish : catalog.menu(restaurant.id())) {
                Set<String> both = new HashSet<>(SearchText.words(dish.name().replaceAll("\\(.*", "")));
                both.retainAll(words);
                if (both.size() > best.size()) {
                    best = both;
                }
            }
        }
        return new TreeSet<>(best);
    }
}
