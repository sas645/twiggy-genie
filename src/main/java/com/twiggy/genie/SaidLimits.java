package com.twiggy.genie;

import com.twiggy.catalog.Dish;
import com.twiggy.catalog.DishSafety;
import com.twiggy.common.Allergen;
import com.twiggy.profile.Profile;
import com.twiggy.profile.ProfileInput;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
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
                    + "(?:₹|rs\\.?|inr)?\\s*(\\d[\\d,]{0,6}+(?:\\.\\d+)?+(?:\\s?k\\b)?+)"
                    + "(?!\\s*(?:-|min|km|kcal|cal|star|people|person|each|per|dish|item|piece|plate|portion))"
                    + "|(\\d[\\d,]{0,6}+)\\s*(?:rs|rupees|rupaye)?\\s*(?:ke andar|se kam|or less|max\\b|budget)");
    private static final int CHEAPER_THAN_ANYTHING = 20;        // "under 5" can't mean rupees
    private static final Pattern NO_MONEY_LIMIT = Pattern.compile(
            "\\b(?:no (?:budget|price limit|money limit)|(?:forget|ignore|drop) the (?:budget|price|limit)|any price"
                    + "|(?:budget|price|money) (?:doesn'?t|does not) matter|money is no (?:issue|problem))\\b");
    private static final Pattern DIET = Pattern.compile(
            "\\b(?:i'?m|i am|we'?re|we are)\\s+(?:a |an |all |both |pure |strictly |strict )*(vegetarian|veg|vegan|jain|eggetarian)\\b"
                    + "|\\b(pure veg|vegan)\\b");
    private static final Pattern WITHOUT = Pattern.compile(
            "\\b(?:no|without|avoid|(?<!not )allergic to|allergy to|(?:can'?t|cannot|don'?t) (?:eat|have))\\s+([^.;!?]+)"
                    + "|\\b((?:tree )?[a-z]+)[- ]free\\b|\\b((?:tree )?[a-z]+) allergy\\b");

    // Hinglish: "doodh ke bina", "anda nahi chahiye", "mungfali se allergy hai". A bare "nahi" counts only at the end:
    // "paneer nahi hai kya?" asks for paneer
    private static final String FOODS = "((?:[a-z]+(?:,| aur| ya| and) )*[a-z]+)";      // "doodh, anda aur mungfali"
    private static final String HAS_ALLERGY = "\\b" + FOODS + " (?:se|ki|ka) allerg(?:y|ic)\\b(?! na?hi)"
            + "|\\ballerg(?:y|ic) hai " + FOODS + " (?:se|ki|ka)\\b";
    private static final Pattern HINGLISH_WITHOUT = Pattern.compile(HAS_ALLERGY + "|\\b" + FOODS + " ke bina\\b|\\bbina " + FOODS
            + "\\b|\\b" + FOODS + "(?: wal[aie](?: [a-z]+)?)? (?:na?hin?|mat)\\b(?= chahiye| chaleg| kha| da?al|\\s*[.!,]?\\s*$)");

    private static final Pattern ALLERGY = Pattern.compile(
            "(?<!not )\\b(?:allergic|allergy|allergies) to\\s+([^.;!?]+)"
                    + "|\\b(?!(?:an?|any|my|no|the|have|has|food|his|her|their|with|and|other|se|ki|ka|koi|mujhe|bhi)\\b)([a-z]+)"
                    + " allerg(?:y|ies)\\b(?! to)|" + HAS_ALLERGY);
    private static final Pattern END_OF_LIST = Pattern.compile("\\b(?:show|give|get|find|order|i|we|what|which|is|are|can|but|so)\\b");
    private static final String SEPARATORS =
            "\\s*(?:,|&|/|\\b(?:and|or|aur|ya|but|so|please|under|below|in|for|give|show|get|find|i|which|what)\\b)\\s*";

    static SaidLimits in(String message) {
        String text = message.toLowerCase(Locale.ROOT).replace('’', '\'');

        Integer money = null;
        Matcher amount = MONEY.matcher(text);
        while (amount.find()) {     // the last one counts: "not under 300, under 500"
            String digits = amount.group(1) != null ? amount.group(1) : amount.group(2);
            int rupees = rupees(digits);
            money = rupees < CHEAPER_THAN_ANYTHING ? money : Integer.valueOf(rupees);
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
            for (String food : wordsIn(without).split(SEPARATORS)) {
                allergens.addAll(asProfile(null, withSingleWords(food)).allergens());
            }
        }
        Matcher hinglish = HINGLISH_WITHOUT.matcher(text);
        while (hinglish.find()) {
            allergens.addAll(asProfile(null, List.of(wordsIn(hinglish).split(SEPARATORS))).allergens());
        }
        return new SaidLimits(money, diet, allergens);
    }

    /** Each way to say it has its own brackets in the pattern; only one of them is filled. */
    private static String wordsIn(Matcher found) {
        return IntStream.rangeClosed(1, found.groupCount()).mapToObj(found::group).filter(Objects::nonNull).findFirst().orElseThrow();
    }

    /** "1,500" and "1.5k" are the same. */
    private static int rupees(String typed) {
        String digits = typed.replaceAll("[,\\s]", "");
        return digits.endsWith("k") ? (int) Math.round(Double.parseDouble(digits.substring(0, digits.length() - 1)) * 1000)
                : (int) Double.parseDouble(digits);
    }

    /** "Forget the budget": the only typed limit that can be taken back, because it is about money and not about health. */
    static boolean dropsMoney(String message) {
        return NO_MONEY_LIMIT.matcher(message.toLowerCase(Locale.ROOT).replace('’', '\'')).find();
    }

    /**
     * Allergies the person names that no dish has data for, like mustard. Only clear words count ("allergic to", "allergy"):
     * "no onions" is a taste. Genie has to say that it can't check them, or silence would sound like "safe".
     */
    static List<String> uncheckedAllergies(String message) {
        List<String> unchecked = new ArrayList<>();
        Matcher allergy = ALLERGY.matcher(message.toLowerCase(Locale.ROOT).replace('’', '\''));
        while (allergy.find()) {
            String words = END_OF_LIST.split(wordsIn(allergy))[0];
            for (String food : words.split(SEPARATORS)) {
                String name = Arrays.stream(food.strip().split("\\s+")).limit(2).collect(Collectors.joining(" "));
                if (!name.isEmpty() && asProfile(null, withSingleWords(name)).allergens().isEmpty()) {
                    unchecked.add(name);
                }
            }
        }
        return unchecked;
    }

    /** "peanut butter" is no allergen we know, but peanut and butter are. Longer texts are sentences, not foods. */
    private static List<String> withSingleWords(String food) {
        List<String> words = new ArrayList<>(List.of(food.strip().split("\\s+")));
        if (words.size() > 2) {
            return List.of(food);
        }
        words.add(food);
        return words;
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
