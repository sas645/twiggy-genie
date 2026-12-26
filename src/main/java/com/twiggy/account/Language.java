package com.twiggy.account;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;

/** The language Genie talks in. Lower case, because the database and the API use these exact words. */
public enum Language {
    english, hinglish;

    static Language read(String word) {
        for (Language language : values()) {
            if (language.name().equals(word)) {
                return language;
            }
        }
        throw new Refusal(RefusalCode.INVALID_LANGUAGE, "Genie doesn't speak that language yet.");
    }

    /** The same sentence in both languages, side by side in the code: this returns the right one. */
    public String pick(String inEnglish, String inHinglish) {
        return this == hinglish ? inHinglish : inEnglish;
    }
}
