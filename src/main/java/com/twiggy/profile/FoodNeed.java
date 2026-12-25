package com.twiggy.profile;

import com.twiggy.common.Allergen;
import com.twiggy.common.Words;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What one guest can't eat, read from a few words: "jain", "vegan", "no peanuts", "allergic to milk". The rules are a normal
 * profile that is never saved, so the same class checks them. Words we have no data for are kept, to warn about them.
 */
public record FoodNeed(String text, Profile rules, List<String> unverified) {

    private static final Set<String> FILLING_WORDS = Set.of("no", "not", "without", "free", "allergic", "allergy", "to", "and",
            "or", "a", "an", "the", "is", "eats", "only", "pure", "strictly", "diet", "person", "food", "allergies", "one", "guest",
            "friend", "anyone", "anything", "everything", "none", "nothing", "normal", "please");

    public static FoodNeed read(String text) {
        String diet = "nonveg";
        List<String> allergens = new ArrayList<>();
        String simple = Words.simplify(text).replace("non veg", "nonveg").replace("tree nut", "tree_nut");
        for (String word : simple.split("[^\\p{L}_]+")) {
            switch (word) {
                case "jain", "veg", "vegetarian", "eggetarian", "nonveg" -> diet = word;
                case "vegan" -> {
                    diet = "veg";
                    allergens.addAll(List.of(Allergen.dairy.name(), Allergen.egg.name()));
                }
                default -> {
                    if (!word.isEmpty() && !FILLING_WORDS.contains(word)) {
                        allergens.add(word.replace('_', ' '));
                    }
                }
            }
        }
        Profile rules = new Profile(0L, new ProfileInput(diet, allergens, null, null, null));
        return new FoodNeed(text.strip(), rules, List.copyOf(rules.unverifiedAllergens()));
    }
}
