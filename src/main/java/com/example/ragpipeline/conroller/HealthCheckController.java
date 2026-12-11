package com.example.ragpipeline.conroller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthCheckController {

    @GetMapping("/healthcheck")
    public Map<String, String> healthcheck() {
        return Map.of("status", "UP");
    }
}
