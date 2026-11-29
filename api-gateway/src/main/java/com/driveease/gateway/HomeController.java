package com.driveease.gateway;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {

    @GetMapping("/")
    public Map<String, String> home() {
        return Map.of(
            "application", "DriveEase API Gateway",
            "status", "UP",
            "message", "DriveEase APIs are running!"
        );
    }
}