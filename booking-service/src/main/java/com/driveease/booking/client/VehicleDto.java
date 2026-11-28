
package com.driveease.booking.client;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** The slice of the vehicle-service response that booking-service cares about. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record VehicleDto(Long id, String registrationNumber, String make, String model, Integer year,
                         String category, BigDecimal dailyRate, String status, Integer odometerKm,
                         BigDecimal ratePerKm, Integer seatingCapacity) {

    // Backward-compatible constructor for existing tests and code.
    public VehicleDto(Long id, String registrationNumber, String make, String model, Integer year,
                      String category, BigDecimal dailyRate, String status, Integer odometerKm) {
        this(id, registrationNumber, make, model, year, category, dailyRate, status, odometerKm,
                BigDecimal.ZERO, 4);
    }
}
