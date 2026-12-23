package com.twiggy.profile;

import java.util.List;

/** What a person typed, not checked yet. Everything is optional; Profile fills in what's missing. */
public record ProfileInput(String diet, List<String> allergens, String city, Integer budget, String address) {

    public static final ProfileInput EMPTY = new ProfileInput(null, null, null, null, null);
}
