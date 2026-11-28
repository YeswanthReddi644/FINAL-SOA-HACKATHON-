package com.driveease.booking.controller;

import com.driveease.booking.client.VehicleDto;
import com.driveease.booking.dto.Dtos.BookingResponse;
import com.driveease.booking.dto.Dtos.CreateBookingRequest;
import com.driveease.booking.dto.Dtos.ReturnRequest;
import com.driveease.booking.security.AuthUser;
import com.driveease.booking.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public BookingResponse create(@Valid @RequestBody CreateBookingRequest req,
                                  @AuthenticationPrincipal AuthUser user) {
        return service.create(user, req);
    }

    /** Admins see every booking; customers see their own. */
    @GetMapping
    public List<BookingResponse> list(@AuthenticationPrincipal AuthUser user) {
        return service.list(user);
    }

    /** Vehicles free for the whole date range, e.g. ?startDate=2026-12-01&endDate=2026-12-05&category=SUV */
    @GetMapping("/availability")
    public List<VehicleDto> availability(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String category) {
        return service.availability(startDate, endDate, category);
    }

    @GetMapping("/{id}")
    public BookingResponse get(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        return service.get(id, user);
    }

    @GetMapping("/vehicle/{vehicleId}")
    @PreAuthorize("hasRole('ADMIN')")
    public List<BookingResponse> forVehicle(@PathVariable Long vehicleId) {
        return service.forVehicle(vehicleId);
    }

    @PostMapping("/{id}/pickup")
    @PreAuthorize("hasRole('ADMIN')")
    public BookingResponse pickup(@PathVariable Long id) {
        return service.pickup(id);
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("hasRole('ADMIN')")
    public BookingResponse returnVehicle(@PathVariable Long id,
                                         @Valid @RequestBody(required = false) ReturnRequest req) {
        return service.returnVehicle(id, req);
    }

    @PostMapping("/{id}/cancel")
    public BookingResponse cancel(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        return service.cancel(id, user);
    }
}
