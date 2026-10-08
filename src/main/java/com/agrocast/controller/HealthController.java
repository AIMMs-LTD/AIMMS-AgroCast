package com.agrocast.controller;

import com.agrocast.service.WeatherService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

@RestController
public class HealthController {

    private final WeatherService weatherService;

    public HealthController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "ok",
                "weatherMode", weatherService.getMode(),
                "today", LocalDate.now().toString());
    }
}
