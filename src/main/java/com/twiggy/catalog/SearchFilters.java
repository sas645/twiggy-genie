package com.twiggy.catalog;

/** What someone searches for. Every part is optional; null means "doesn't matter". */
public record SearchFilters(String query, String restaurantName, String cuisine, Boolean vegOnly, Integer maxPrice,
                            Double minRating, Integer maxEtaMinutes, Integer spiceMin, Integer spiceMax,
                            Boolean includeClosed, Integer limit) {

    SearchFilters withoutPrice() {
        return new SearchFilters(query, restaurantName, cuisine, vegOnly, null, minRating, maxEtaMinutes, spiceMin, spiceMax,
                includeClosed, limit);
    }

    SearchFilters withoutTime() {
        return new SearchFilters(query, restaurantName, cuisine, vegOnly, maxPrice, minRating, null, spiceMin, spiceMax,
                includeClosed, limit);
    }

    SearchFilters withoutSpiceMin() {
        return new SearchFilters(query, restaurantName, cuisine, vegOnly, maxPrice, minRating, maxEtaMinutes, null, spiceMax,
                includeClosed, limit);
    }

    /** The limits that a single dish must keep. The words are checked in CatalogService. */
    boolean allow(Dish dish, int etaMinutes) {
        return (!Boolean.TRUE.equals(vegOnly) || dish.vegType() == VegType.veg)
                && (maxPrice == null || dish.price() <= maxPrice)
                && (spiceMin == null || dish.spiceLevel() >= spiceMin)
                && (spiceMax == null || dish.spiceLevel() <= spiceMax)
                && (maxEtaMinutes == null || etaMinutes <= maxEtaMinutes);
    }
}
