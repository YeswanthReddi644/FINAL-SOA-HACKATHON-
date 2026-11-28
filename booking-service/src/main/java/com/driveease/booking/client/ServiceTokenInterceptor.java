package com.driveease.booking.client;

import com.driveease.booking.security.JwtService;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.stereotype.Component;

/** Adds a short-lived SERVICE-role JWT to every outgoing Feign call so vehicle-service can authorize it. */
@Component
public class ServiceTokenInterceptor implements RequestInterceptor {

    private final JwtService jwtService;

    public ServiceTokenInterceptor(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public void apply(RequestTemplate template) {
        template.header("Authorization", "Bearer " + jwtService.generateServiceToken());
    }
}
