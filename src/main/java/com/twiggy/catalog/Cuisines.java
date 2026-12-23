package com.twiggy.catalog;

import com.twiggy.common.Words;
import java.util.Optional;

/** The eight cuisines of the dataset and the other words people use for them. */
final class Cuisines {

    static Optional<String> read(String word) {
        if (word == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(switch (Words.simplify(word)) {
            case "biryani", "biryanis" -> "Biryani";
            case "chinese", "indo chinese" -> "Chinese";
            case "desserts", "dessert", "sweets", "sweet" -> "Desserts";
            case "healthy", "salad" -> "Healthy";
            case "north indian", "punjabi" -> "North Indian";
            case "seafood", "sea food", "fish" -> "Seafood";
            case "south indian" -> "South Indian";
            case "street food", "chaat" -> "Street Food";
            default -> null;        // not a cuisine we know: the search then uses it as a normal word
        });
    }

    private Cuisines() {}
}
