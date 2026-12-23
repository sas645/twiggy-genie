package com.twiggy.common;

import java.util.Set;

/**
 * The seven allergens the dataset knows, with the other words people use for them, Hindi ones too.
 * Lower case, because the data, the database and the API use these exact words.
 */
public enum Allergen {
    dairy("milk", "lactose", "cheese", "paneer", "butter", "ghee", "cream", "curd", "dahi", "doodh"),
    egg("eggs", "anda"),
    gluten("wheat", "maida", "atta", "gehun", "barley", "semolina", "sooji", "suji", "rava"),
    peanut("peanuts", "groundnut", "groundnuts", "moongphali", "mungfali", "moongfali"),
    shellfish("prawn", "prawns", "shrimp", "shrimps", "crab", "crabs", "lobster", "jhinga", "crustacean", "crustaceans"),
    soy("soya", "soybean", "soybeans", "tofu"),
    tree_nut("tree nuts", "treenut", "treenuts", "cashew", "cashews", "kaju", "almond", "almonds", "badam",
            "pistachio", "pistachios", "pista", "walnut", "walnuts", "akhrot");

    private final Set<String> otherWords;

    Allergen(String... otherWords) {
        this.otherWords = Set.of(otherWords);
    }

    public boolean isMeantBy(String word) {
        String simple = Words.simplify(word);
        return simple.equals(Words.simplify(name())) || otherWords.contains(simple);
    }
}
