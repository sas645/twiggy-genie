package com.twiggy.catalog;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Splits text into words that can be compared: "Biryanis" and "biryani" are the same word, "please" says nothing. */
final class SearchText {

    private static final Set<String> SAY_NOTHING = Set.of("a", "an", "the", "some", "food", "dish", "dishes", "please", "any");

    static Set<String> words(String text) {
        return words(text, Set.of());
    }

    private static Set<String> words(String text, Set<String> leftOut) {
        Set<String> words = new HashSet<>();
        // split at everything that isn't a letter or a digit, in any script
        for (String word : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{M}\\p{N}]+")) {
            if (!word.isEmpty() && !leftOut.contains(word)) {
                words.add(singular(word));
            }
        }
        return words;
    }

    /** The words a person searches with. Nothing typed means no words, and no words match everything. */
    static Set<String> searchWords(String text) {
        Set<String> words = text == null ? new HashSet<>() : words(text, SAY_NOTHING);
        words.removeAll(SAY_NOTHING);       // once more, because "foods" has become "food"
        return words;
    }

    private static String singular(String word) {
        if (word.endsWith("ies") && word.length() > 4) {
            return word.substring(0, word.length() - 3) + "y";      // curries, curry
        }
        if (word.endsWith("s") && !word.endsWith("ss") && word.length() > 3) {
            return word.substring(0, word.length() - 1);            // rolls, roll
        }
        return word;
    }

    private SearchText() {}
}
