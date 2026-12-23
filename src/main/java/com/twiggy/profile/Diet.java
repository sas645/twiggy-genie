package com.twiggy.profile;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import com.twiggy.common.Words;

/** Lower case, because the database and the API use these exact words. */
public enum Diet {
    veg, jain, eggetarian, nonveg;

    /** Reads the words people use. No diet means veg: the safe guess. */
    public static Diet read(String word) {
        if (word == null || word.isBlank()) {
            return veg;
        }
        return switch (Words.simplify(word).replace(" ", "")) {
            case "veg", "vegetarian" -> veg;
            case "jain" -> jain;
            case "eggetarian", "eggitarian", "egg" -> eggetarian;
            case "nonveg", "nonvegetarian" -> nonveg;
            default -> throw new Refusal(RefusalCode.INVALID_DIET, "Unknown diet: " + word + ".");
        };
    }
}
