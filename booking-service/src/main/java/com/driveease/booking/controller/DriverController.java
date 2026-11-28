
package com.driveease.booking.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.driveease.booking.model.Driver;
import com.driveease.booking.repository.DriverRepository;

@RestController
@RequestMapping("/api/drivers")
public class DriverController {

    private final DriverRepository repository;

    public DriverController(DriverRepository repository) {
        this.repository = repository;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public Driver addDriver(@RequestBody Driver driver) {
        driver.setAvailable(true);
        return repository.save(driver);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<Driver> listDrivers() {
        return repository.findAll();
    }

    @GetMapping("/available")
    @PreAuthorize("hasRole('ADMIN')")
    public List<Driver> availableDrivers() {
        return repository.findByAvailableTrueOrderByIdAsc();
    }
}
