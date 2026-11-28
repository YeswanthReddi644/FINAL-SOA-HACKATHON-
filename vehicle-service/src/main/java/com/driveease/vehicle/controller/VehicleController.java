package com.driveease.vehicle.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.driveease.vehicle.dto.Dtos.StatusUpdateRequest;
import com.driveease.vehicle.dto.Dtos.VehicleRequest;
import com.driveease.vehicle.dto.Dtos.VehicleResponse;
import com.driveease.vehicle.model.Category;
import com.driveease.vehicle.model.VehicleStatus;
import com.driveease.vehicle.service.VehicleService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {

    private final VehicleService service;

    @Value("${server.port}")
    private String serverPort;

    public VehicleController(VehicleService service) {
        this.service = service;
    }

    /** Any authenticated user. Optional filters: ?status=AVAILABLE&category=SUV */
    @GetMapping
    public List<VehicleResponse> list(
            @RequestParam(required = false) VehicleStatus status,
            @RequestParam(required = false) Category category) {

        System.out.println("Request handled by Vehicle Service on port: " + serverPort);
        return service.search(status, category).stream()
                .map(VehicleResponse::from)
                .toList();
    }

    /** Vehicles that are free right now. */
    @GetMapping("/available")
    public List<VehicleResponse> available(
            @RequestParam(required = false) Category category) {

        return service.search(VehicleStatus.AVAILABLE, category).stream()
                .map(VehicleResponse::from)
                .toList();
    }

    /** Available vehicles that can accommodate the requested passengers. */
    @GetMapping("/available/passengers")
    public List<VehicleResponse> availableForPassengers(
            @RequestParam Integer passengers) {

        return service.searchAvailableForPassengers(passengers).stream()
                .map(VehicleResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public VehicleResponse get(@PathVariable Long id) {
        return VehicleResponse.from(service.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public VehicleResponse create(@Valid @RequestBody VehicleRequest req) {
        return VehicleResponse.from(service.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public VehicleResponse update(@PathVariable Long id, @Valid @RequestBody VehicleRequest req) {
        return VehicleResponse.from(service.update(id, req));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    /** Admins (maintenance) and the booking-service (rent/return) change vehicle state through here. */
    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','SERVICE')")
    public VehicleResponse changeStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusUpdateRequest req) {

        return VehicleResponse.from(service.changeStatus(id, req));
    }
}