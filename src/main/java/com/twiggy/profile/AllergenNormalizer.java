package com.twiggy.profile;

import com.twiggy.common.Allergen;
import com.twiggy.common.Words;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

/** Turns the words people type ("Peanuts", "kaju") into the allergens the dataset knows. */
final class AllergenNormalizer {

    private static final int LONGEST_WORD = 60;     // the size of the database column

    /** Unverified words, such as sesame, have no data behind them. We keep them and warn, instead of dropping them silently. */
    record Result(SortedSet<Allergen> known, SortedSet<String> unverified) {}

    static Result normalize(List<String> words) {
        Result result = new Result(new TreeSet<>(), new TreeSet<>());
        for (String word : words == null ? List.<String>of() : words) {
            if (word == null || word.isBlank()) {
                continue;
            }
            List<Allergen> known = meaningOf(word);
            result.known().addAll(known);
            if (known.isEmpty()) {
                String simple = Words.simplify(word);
                result.unverified().add(simple.substring(0, Math.min(simple.length(), LONGEST_WORD)));
            }
        }
        return result;
    }

    private static List<Allergen> meaningOf(String word) {
        String simple = Words.simplify(word);
        if (simple.equals("nut") || simple.equals("nuts")) {
            return List.of(Allergen.peanut, Allergen.tree_nut);     // could mean either, so block both
        }
        return List.of(Allergen.values()).stream().filter(allergen -> allergen.isMeantBy(word)).toList();
    }

    private AllergenNormalizer() {}
}
