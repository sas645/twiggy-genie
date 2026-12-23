package com.twiggy.web;

import com.twiggy.catalog.Catalog;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Tells Render whether the app can take visitors. It never asks the database: a ping every 10 minutes would keep Neon awake. */
@RestController
class HealthController {

    private final Catalog catalog;

    HealthController(Catalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/api/health")
    ResponseEntity<Map<String, String>> health() {
        if (!catalog.isLoaded()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("status", "starting"));
        }
        return ResponseEntity.ok(Map.of("status", "ok"));
    }
}
