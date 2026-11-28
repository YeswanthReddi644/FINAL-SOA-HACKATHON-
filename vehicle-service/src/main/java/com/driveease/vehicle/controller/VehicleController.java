package com.driveease.vehicle.controller;

import com.driveease.vehicle.dto.Dtos.StatusUpdateRequest;
import com.driveease.vehicle.dto.Dtos.VehicleRequest;
import com.driveease.vehicle.dto.Dtos.VehicleResponse;
import com.driveease.vehicle.model.Category;
import com.driveease.vehicle.model.VehicleStatus;
import com.driveease.vehicle.service.VehicleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {

    private final VehicleService service;

    public VehicleController(VehicleService service) {
        this.service = service;
    }

    /** Any authenticated user. Optional filters: ?status=AVAILABLE&category=SUV */
    @GetMapping
    public List<VehicleResponse> list(@RequestParam(required = false) VehicleStatus status,
                                      @RequestParam(required = false) Category category) {
        return service.search(status, category).stream().map(VehicleResponse::from).toList();
    }

    /** Vehicles that are free right now. */
    @GetMapping("/available")
    public List<VehicleResponse> available(@RequestParam(required = false) Category category) {
        return service.search(VehicleStatus.AVAILABLE, category).stream().map(VehicleResponse::from).toList();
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
    public VehicleResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest req) {
        return VehicleResponse.from(service.changeStatus(id, req));
    }
}
