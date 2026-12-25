package com.twiggy.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WordSearchTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            a paneer biryani please                | {query=biryani paneer}
            something spicy in 30 min              | {spice_min=3, max_eta_minutes=30}
            chinese food                           | {cuisine=Chinese}
            koi meetha                             | {cuisine=Desserts}
            how was your day                       | {}
            I'm vegetarian, no peanuts             | {}
            """)
    void findsTheFoodInASentence(String message, String filters) {
        Catalog catalog = new Catalog();
        catalog.load(CatalogFiles.restaurants(), CatalogFiles.dishes());
        assertThat(new WordSearch(catalog).read(message)).hasToString(filters);
    }
}
