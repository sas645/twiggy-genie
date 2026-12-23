package com.twiggy.catalog;

import jakarta.persistence.EntityManager;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Fills an empty database with the dataset. On every later start the restaurants are already there. */
@Component
class CatalogSeeder implements ApplicationRunner {

    private final EntityManager database;

    CatalogSeeder(EntityManager database) {
        this.database = database;
    }

    @Override
    @Transactional      // all or nothing: a half-filled catalogue would look finished on the next start
    public void run(ApplicationArguments args) {
        long restaurants = database.createQuery("select count(r) from Restaurant r", Long.class).getSingleResult();
        if (restaurants > 0) {
            return;
        }
        // persist is a plain insert. A repository's save() would first ask the database about each of the 3,000 ids
        CatalogFiles.restaurants().forEach(database::persist);
        CatalogFiles.dishes().forEach(database::persist);
    }
}
