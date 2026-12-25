package com.twiggy.genie;

import com.twiggy.catalog.Dish;
import com.twiggy.catalog.DishSafety;
import com.twiggy.common.Allergen;
import com.twiggy.profile.Profile;
import com.twiggy.profile.ProfileInput;
import java.util.List;
import java.util.Locale;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The limits a person types in the chat: "under 300", "no peanuts", "I'm vegetarian". Code reads them, so they hold even
 * when the model forgets them. They come on top of the profile and can never loosen it.
 */
record SaidLimits(@Nullable Integer money, @Nullable String diet, SortedSet<Allergen> allergens) {

    static final SaidLimits NONE = new SaidLimits(null, null, new TreeSet<>());

    // "*+" takes all the digits or none: otherwise "under 30 minutes" would be read as "under 3"
    private static final Pattern MONEY = Pattern.compile(
            "\\b(?:under|below|within|less than|not more than|no more than|at most|up ?to|max(?:imum)?|budget(?: is| of)?)\\s*"
                    + "(?:₹|rs\\.?|inr)?\\s*(\\d[\\d,]{0,6}+)(?!\\s*(?:-|min|km|kcal|cal|star|people|each|per|dish))"
                    + "|(\\d[\\d,]{0,6}+)\\s*(?:rs|rupees|rupaye)?\\s*(?:ke andar|se kam)");
    private static final Pattern DIET = Pattern.compile(
            "\\b(?:i'?m|i am|we'?re|we are)\\s+(?:a |an |all |both |pure |strictly |strict )*(vegetarian|veg|vegan|jain|eggetarian)\\b"
                    + "|\\b(pure veg|vegan)\\b");
    private static final Pattern WITHOUT = Pattern.compile(
            "\\b(?:no|without|avoid|(?<!not )allergic to|allergy to|(?:can'?t|cannot|don'?t) (?:eat|have))\\s+([^.;!?]+)"
                    + "|\\b((?:tree )?[a-z]+)[- ]free\\b|\\b((?:tree )?[a-z]+) allergy\\b");

    static SaidLimits in(String message) {
        String text = message.toLowerCase(Locale.ROOT).replace('’', '\'');

        Integer money = null;
        Matcher amount = MONEY.matcher(text);
        while (amount.find()) {     // the last one counts: "not under 300, under 500"
            String digits = amount.group(1) != null ? amount.group(1) : amount.group(2);
            money = Integer.valueOf(digits.replace(",", ""));
        }

        String diet = null;
        SortedSet<Allergen> allergens = new TreeSet<>();
        Matcher person = DIET.matcher(text);
        if (person.find()) {
            String word = person.group(1) != null ? person.group(1) : person.group(2);
            diet = word.equals("jain") || word.equals("eggetarian") ? word : "veg";
            if (word.equals("vegan")) {
                allergens.addAll(List.of(Allergen.dairy, Allergen.egg));
            }
        }

        Matcher without = WITHOUT.matcher(text);
        while (without.find()) {
            String words = without.group(1) != null ? without.group(1)
                    : without.group(2) != null ? without.group(2) : without.group(3);
            allergens.addAll(asProfile(null, List.of(words.split("\\s*(?:,|&|/|\\band\\b|\\bor\\b|\\bbut\\b|\\bplease\\b|\\bunder\\b|\\bbelow\\b|\\bin\\b|\\bfor\\b)\\s*")))
                    .allergens());
        }
        return new SaidLimits(money, diet, allergens);
    }

    /** What was said before, plus what was said now. A new amount or diet replaces the old one; allergens only add up. */
    SaidLimits plus(SaidLimits newer) {
        SortedSet<Allergen> all = new TreeSet<>(allergens);
        all.addAll(newer.allergens);
        return new SaidLimits(newer.money == null ? money : newer.money, newer.diet == null ? diet : newer.diet, all);
    }

    /** The reasons against a dish, found by the same class that checks the profile. */
    List<String> conflicts(Dish dish) {
        return DishSafety.conflicts(asProfile(diet, allergens.stream().map(Allergen::name).toList()), dish);
    }

    boolean isAboveMoney(int total) { return money != null && total > money; }

    boolean limitsFood() { return diet != null || !allergens.isEmpty(); }

    String asText() {
        String text = (money == null ? "" : "at most ₹" + money + ". ") + (diet == null ? "" : "diet " + diet + ". ")
                + (allergens.isEmpty() ? "" : "no " + allergens + ".");
        return text.isEmpty() ? "nothing" : text.strip();
    }

    /** A profile that is never saved. The profile already knows what "kaju" and "nuts" mean. */
    private static Profile asProfile(@Nullable String diet, List<String> words) {
        List<String> first = words.subList(0, Math.min(words.size(), 20));
        return new Profile(0L, new ProfileInput(diet == null ? "nonveg" : diet, first, null, null, null));
    }
}
