package com.ledge.common.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Lightweight public liveness endpoint for Render health checks and uptime monitors.
 */
@RestController
public class HealthController {

    @GetMapping({"/heath", "/health"})
    public Map<String, Object> health() {
        return Map.of(
                "status", "UP",
                "service", "ledge-erp",
                "timestamp", Instant.now().toString()
        );
    }
}
