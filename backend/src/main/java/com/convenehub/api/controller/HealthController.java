package com.convenehub.api.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
public class HealthController {

    @GetMapping("/")
    public Map<String, Object> root() {
        return Map.of(
                "service", "ConveneHub Ticketing API",
                "stack", "Java 21 + Spring Boot + PostgreSQL",
                "status", "UP"
        );
    }

    @GetMapping("/api/v1/health")
    public Map<String, Object> health() {
        return Map.of(
                "success", true,
                "status", "ok",
                "timestamp", Instant.now().toString()
        );
    }
}
