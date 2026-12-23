package com.twiggy.common;

import java.util.Locale;

/** Makes words comparable: "Tree_Nuts", "tree-nuts" and " tree  nuts " all become "tree nuts". */
public final class Words {

    public static String simplify(String text) {
        return text.strip().toLowerCase(Locale.ROOT).replaceAll("[-_\\s]+", " ");
    }

    private Words() {}
}
