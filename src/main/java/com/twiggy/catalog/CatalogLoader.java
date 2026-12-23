package com.twiggy.catalog;

import jakarta.persistence.EntityManager;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs once at every start. The first time it fills the empty database with the dataset; every time it loads the dishes
 * into memory. It is an ApplicationRunner and not a constructor, because the Docker build starts the app without a database.
 */
@Component
class CatalogLoader implements ApplicationRunner {

    private final EntityManager database;
    private final Catalog catalog;

    CatalogLoader(EntityManager database, Catalog catalog) {
        this.database = database;
        this.catalog = catalog;
    }

    @Override
    @Transactional      // all or nothing: a half-filled database would look finished on the next start
    public void run(ApplicationArguments args) {
        long restaurants = database.createQuery("select count(r) from Restaurant r", Long.class).getSingleResult();
        if (restaurants == 0) {
            // persist is a plain insert. A repository's save() would first ask the database about each of the 3,000 ids
            CatalogFiles.restaurants().forEach(database::persist);
            CatalogFiles.dishes().forEach(database::persist);
        }
        catalog.load(
                database.createQuery("select r from Restaurant r order by r.id", Restaurant.class).getResultList(),
                // "join fetch" brings the allergens along, instead of one more query for each dish
                database.createQuery("select d from Dish d left join fetch d.allergens order by d.id", Dish.class).getResultList());
    }
}
