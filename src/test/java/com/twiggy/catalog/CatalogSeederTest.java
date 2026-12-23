package com.twiggy.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Creates the tables with Flyway, starts the app and looks at what it stored. */
@SpringBootTest
class CatalogSeederTest {

    @Autowired
    CatalogSeeder seeder;

    @Autowired
    JdbcClient sql;

    @Test
    void storesTheWholeDatasetOnce() {
        seeder.run(null);       // the app's own start already ran it: a second run must add nothing

        assertEquals(120, count("select count(*) from restaurants"));
        assertEquals(3000, count("select count(*) from dishes"));
        assertEquals(8, count("select count(*) from restaurants where description_flagged"));
    }

    @Test
    void keepsIdsAndAllergensFromTheDataset() {
        assertEquals("Mysore Masala Dosa", sql.sql("select name from dishes where id = 'D0001'").query(String.class).single());

        long inTheFile = CatalogFiles.dishes().stream().mapToLong(dish -> dish.allergens().size()).sum();
        assertEquals(inTheFile, count("select count(*) from dish_allergens"));
    }

    private long count(String query) {
        return sql.sql(query).query(Long.class).single();
    }
}
