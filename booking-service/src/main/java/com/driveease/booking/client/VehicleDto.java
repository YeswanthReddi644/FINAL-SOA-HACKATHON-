package com.driveease.booking.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/** The slice of the vehicle-service response that booking-service cares about. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record VehicleDto(Long id, String registrationNumber, String make, String model, Integer year,
                         String category, BigDecimal dailyRate, String status, Integer odometerKm) {}
