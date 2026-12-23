package com.twiggy.catalog;

import com.twiggy.common.City;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "restaurants")
public class Restaurant {

    @Id
    private String id;
    private String name;
    @Enumerated(EnumType.STRING)
    private City city;
    private String cuisine;
    private String descriptionRaw;
    private String descriptionClean;
    private boolean descriptionFlagged;
    private double lat;
    private double lng;
    private BigDecimal rating;
    private String openHours;
    private boolean isOpen;
    private int priceBand;

    /** Only for JPA, which builds an empty object and then fills the fields. */
    protected Restaurant() {}

    Restaurant(CatalogFiles.RestaurantRow row) {
        id = row.id();
        name = row.name();
        city = row.city();
        cuisine = row.cuisine();
        DescriptionSanitizer.Cleaned cleaned = DescriptionSanitizer.clean(row.description());
        descriptionRaw = row.description();
        descriptionClean = cleaned.text();
        descriptionFlagged = cleaned.flagged();
        lat = row.lat();
        lng = row.lng();
        rating = row.rating();
        openHours = row.openHours();
        isOpen = row.isOpen();
        priceBand = row.priceBand();
    }

    public String id() { return id; }

    public String name() { return name; }

    public City city() { return city; }

    public String cuisine() { return cuisine; }

    /** The cleaned text. Nothing outside this class can read the raw one. */
    public String description() { return descriptionClean; }

    public boolean descriptionFlagged() { return descriptionFlagged; }

    public double lat() { return lat; }

    public double lng() { return lng; }

    public double rating() { return rating.doubleValue(); }

    public String openHours() { return openHours; }

    public boolean isOpen() { return isOpen; }
}
