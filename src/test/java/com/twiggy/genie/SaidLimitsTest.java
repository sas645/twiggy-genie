package com.twiggy.genie;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** What code reads out of a sentence. The first lines are sample intents of the brief. */
class SaidLimitsTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "-", textBlock = """
            order something spicy under 300 that arrives in 30 minutes, no peanuts, I am vegetarian | 300 | veg  | [peanut]
            get me a light jain lunch                                                               | -   | -    | []
            a vegetarian dinner without dairy under 350                                             | 350 | -    | [dairy]
            jain food, gluten free                                                                  | -   | -    | [gluten]
            chinese food, I am allergic to soy                                                      | -   | -    | [soy]
            a dessert under 150                                                                     | 150 | -    | []
            order 10 paneer biryanis for the office                                                 | -   | -    | []
            something below ₹1,500 please                                                           | 1500 | -   | []
            kuch spicy chahiye 300 ke andar                                                         | 300 | -    | []
            anything that comes in under 30 minutes                                                 | -   | -    | []
            under 200 calories                                                                      | -   | -    | []
            not under 300, make it under 500                                                        | 500 | -    | []
            I’m Jain and I can’t eat nuts                                                           | -   | jain | [peanut, tree_nut]
            nut-free, no milk or eggs                                                               | -   | -    | [dairy, egg, peanut, tree_nut]
            peanut allergy here                                                                     | -   | -    | [peanut]
            I'm not allergic to peanuts                                                             | -   | -    | []
            no onion, no garlic                                                                     | -   | -    | []
            I want veg biryani                                                                      | -   | -    | []
            I'm vegan                                                                               | -   | veg  | [dairy, egg]
            biryani for the team, 1.5k max                                                          | -   | -    | []
            biryani for the team under 1.5k                                                         | 1500 | -   | []
            300 or less please                                                                      | 300 | -    | []
            dinner for up to 4 people                                                               | -   | -    | []
            something under 5                                                                       | -   | -    | []
            I'm allergic to peanut butter                                                           | -   | -    | [dairy, peanut]
            mujhe mungfali se allergy hai, koi chaat dikhao                                         | -   | -    | [peanut]
            mujhe mungfali se allergy nahi hai                                                      | -   | -    | []
            chinese khana hai par soya nahi                                                         | -   | -    | [soy]
            doodh wali cheez nahi chalegi, kuch healthy do                                          | -   | -    | [dairy]
            anda nahi chahiye, 200 ke andar                                                         | 200 | -    | [egg]
            kaju ke bina kuch meetha                                                                | -   | -    | [tree_nut]
            doodh aur mungfali se allergy hai                                                       | -   | -    | [dairy, peanut]
            mujhe allergy hai mungfali se                                                           | -   | -    | [peanut]
            anda, kaju ya soya nahi chahiye                                                         | -   | -    | [egg, soy, tree_nut]
            paneer nahi hai kya?                                                                    | -   | -    | []
            pyaaz lehsun ke bina khana chahiye                                                      | -   | -    | []
            """)
    void readsWhatThePersonTyped(String message, Integer money, String diet, String allergens) {
        SaidLimits said = SaidLimits.in(message);

        assertThat(said.money()).isEqualTo(money);
        assertThat(said.diet()).isEqualTo(diet);
        assertThat(said.allergens()).hasToString(allergens);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            I'm allergic to mustard, show me a curry | [mustard]
            allergic to peanuts and sesame           | [sesame]
            I have a mushroom allergy                | [mushroom]
            I have an allergy to kiwi                | [kiwi]
            I'm allergic to nuts                     | []
            any allergies in this?                   | []
            I have no allergies                      | []
            no onion please                          | []
            mujhe mungfali se allergy hai            | []
            til se allergy hai                       | [til]
            til aur mungfali se allergy hai          | [til]
            mujhe allergy hai til se                 | [til]
            mujhe koi allergy nahi hai               | []
            """)
    void noticesAllergiesThatNoDishHasDataFor(String message, String unchecked) {
        assertThat(SaidLimits.uncheckedAllergies(message)).hasToString(unchecked);
    }

    @ParameterizedTest
    @CsvSource({"forget the budget,true", "money doesn't matter,true", "no budget,true", "budget 300,false", "no peanuts,false"})
    void onlyTheMoneyLimitCanBeTakenBack(String message, boolean dropped) {
        assertThat(SaidLimits.dropsMoney(message)).isEqualTo(dropped);
    }

    @Test
    void allergensAddUpAndANewAmountReplacesTheOldOne() {
        SaidLimits said = SaidLimits.in("no peanuts, under 300").plus(SaidLimits.in("no soy, under 400")).plus(SaidLimits.in("hi"));

        assertThat(said.money()).isEqualTo(400);
        assertThat(said.allergens()).hasToString("[peanut, soy]");
        assertThat(said.isAboveMoney(400)).isFalse();
        assertThat(said.isAboveMoney(401)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"yes,YES", "Yes!,YES", "haan ji,YES", "ok,YES", "'yes, but make it two',OTHER", "yes is it spicy,OTHER",
            "no,NO", "ruko,NO", "no peanuts,OTHER", "'',OTHER"})
    void aYesIsTheWholeMessage(String message, ShortAnswer expected) {
        assertThat(ShortAnswer.in(message)).isEqualTo(expected);
    }

    @Test
    void knowsAMessageThatPointsAtNothing() {
        assertThat(ShortAnswer.pointsBack("make it two")).isTrue();
        assertThat(ShortAnswer.pointsBack("make it a double cheese pizza with extra cheese")).isFalse();
        assertThat(ShortAnswer.pointsBack("order dosa")).isFalse();
    }
}
