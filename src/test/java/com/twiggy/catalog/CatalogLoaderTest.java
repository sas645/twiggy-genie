package com.twiggy.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Creates the tables with Flyway, starts the app and looks at what it stored and loaded. */
@SpringBootTest
@AutoConfigureMockMvc
class CatalogLoaderTest {

    @Autowired
    CatalogLoader loader;

    @Autowired
    Catalog catalog;

    @Autowired
    JdbcClient sql;

    @Test
    void storesTheWholeDatasetOnce() {
        loader.run(null);       // the app's own start already ran it: a second run must add nothing

        assertEquals(120, count("select count(*) from restaurants"));
        assertEquals(3000, count("select count(*) from dishes"));
        assertEquals(8, count("select count(*) from restaurants where description_flagged"));
    }

    @Test
    void memoryHoldsTheSameDishesAsTheFile() {
        for (Dish inFile : CatalogFiles.dishes()) {
            Dish inMemory = catalog.dish(inFile.id()).orElseThrow();
            assertEquals(List.copyOf(inFile.allergens()), List.copyOf(inMemory.allergens()), inFile.id());
            assertEquals(inFile.price(), inMemory.price(), inFile.id());
        }
        assertEquals(25, catalog.menu("R001").size());
    }

    @Test
    void beforeTheStartIsDoneItSaysSoInsteadOfNothingFound() {
        Catalog empty = new Catalog();

        assertFalse(empty.isLoaded());
        assertThrows(IllegalStateException.class, empty::restaurants);
    }

    private long count(String query) {
        return sql.sql(query).query(Long.class).single();
    }
}
