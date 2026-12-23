package com.twiggy.catalog;

import com.twiggy.common.Allergen;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.SortedSet;
import java.util.TreeSet;
import org.hibernate.annotations.SortNatural;

@Entity
@Table(name = "dishes")
public class Dish {

    @Id
    private String id;
    private String restaurantId;
    private String name;
    @Enumerated(EnumType.STRING)
    private VegType vegType;
    private boolean jainFriendly;
    private int spiceLevel;
    private int price;
    private int prepMinutes;
    private BigDecimal rating;

    @ElementCollection
    @CollectionTable(name = "dish_allergens", joinColumns = @JoinColumn(name = "dish_id"))
    @Column(name = "allergen")
    @Enumerated(EnumType.STRING)
    @SortNatural
    private SortedSet<Allergen> allergens = new TreeSet<>();

    /** Only for JPA, which builds an empty object and then fills the fields. */
    protected Dish() {}

    Dish(CatalogFiles.DishRow row) {
        id = row.id();
        restaurantId = row.restaurantId();
        name = row.name();
        vegType = row.vegType();
        jainFriendly = row.jainFriendly();
        spiceLevel = row.spiceLevel();
        price = row.price();
        prepMinutes = row.prepMinutes();
        rating = row.rating();
        allergens.addAll(row.allergens());
    }

    public String id() { return id; }

    public String restaurantId() { return restaurantId; }

    public String name() { return name; }

    public VegType vegType() { return vegType; }

    public boolean jainFriendly() { return jainFriendly; }

    public int spiceLevel() { return spiceLevel; }

    public int price() { return price; }

    public int prepMinutes() { return prepMinutes; }

    public double rating() { return rating.doubleValue(); }

    public SortedSet<Allergen> allergens() { return allergens; }
}
