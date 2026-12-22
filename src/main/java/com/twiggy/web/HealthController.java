package com.twiggy.web;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tells Render and the keep-alive ping that the app is awake.
 * It must never touch the database: the ping runs all day, and the free database has to sleep.
 */
@RestController
class HealthController {

    @GetMapping("/api/health")
    Map<String, String> health() {
        return Map.of("status", "ok");
    }
}
