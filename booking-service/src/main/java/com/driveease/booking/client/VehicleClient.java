package com.driveease.booking.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * Declarative REST client. "vehicle-service" is resolved through Eureka and load-balanced client-side,
 * so no host/port is ever hard-coded. Calls carry a service JWT (see ServiceTokenInterceptor).
 */
@FeignClient(name = "vehicle-service")
public interface VehicleClient {

    @GetMapping("/api/vehicles/{id}")
    VehicleDto getVehicle(@PathVariable("id") Long id);

    @GetMapping("/api/vehicles")
    List<VehicleDto> listVehicles(@RequestParam(value = "category", required = false) String category);

    @PutMapping("/api/vehicles/{id}/status")
    VehicleDto updateStatus(@PathVariable("id") Long id, @RequestBody VehicleStatusUpdate update);
}
