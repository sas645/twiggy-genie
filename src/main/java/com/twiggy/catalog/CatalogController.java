package com.twiggy.catalog;

import com.twiggy.profile.ProfileService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Search and menus over plain HTTP. No rules in here: it only translates the address into a call. */
@RestController
class CatalogController {

    private final CatalogService catalog;
    private final ProfileService profiles;

    CatalogController(CatalogService catalog, ProfileService profiles) {
        this.catalog = catalog;
        this.profiles = profiles;
    }

    @GetMapping("/api/restaurants")
    SearchResult search(@AuthenticationPrincipal Long userId,
                        @RequestParam(required = false) String query,
                        @RequestParam(name = "restaurant_name", required = false) String restaurantName,
                        @RequestParam(required = false) String cuisine,
                        @RequestParam(name = "veg_only", required = false) Boolean vegOnly,
                        @RequestParam(name = "max_price", required = false) Integer maxPrice,
                        @RequestParam(name = "min_rating", required = false) Double minRating,
                        @RequestParam(name = "max_eta_minutes", required = false) Integer maxEtaMinutes,
                        @RequestParam(name = "spice_min", required = false) Integer spiceMin,
                        @RequestParam(name = "spice_max", required = false) Integer spiceMax,
                        @RequestParam(name = "include_closed", required = false) Boolean includeClosed,
                        @RequestParam(required = false) Integer limit) {
        var filters = new SearchFilters(query, restaurantName, cuisine, vegOnly, maxPrice, minRating, maxEtaMinutes,
                spiceMin, spiceMax, includeClosed, limit);
        return catalog.search(filters, profiles.of(userId));
    }

    @GetMapping("/api/restaurants/{id}/menu")
    Menu menu(@AuthenticationPrincipal Long userId, @PathVariable String id) {
        return catalog.menu(id, profiles.of(userId));
    }
}
