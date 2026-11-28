package com.driveease.vehicle.dto;

import com.driveease.vehicle.model.Category;
import com.driveease.vehicle.model.Vehicle;
import com.driveease.vehicle.model.VehicleStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public final class Dtos {
    private Dtos() {}

    public record VehicleRequest(
            @NotBlank String registrationNumber,
            @NotBlank String make,
            @NotBlank String model,
            @NotNull @Min(1990) @Max(2100) Integer year,
            @NotNull Category category,
            @NotNull @DecimalMin("0.01") BigDecimal dailyRate,
            @Min(0) Integer odometerKm) {}

    public record StatusUpdateRequest(@NotNull VehicleStatus status, @Min(0) Integer odometerKm) {}

    public record VehicleResponse(Long id, String registrationNumber, String make, String model, Integer year,
                                  String category, BigDecimal dailyRate, String status, Integer odometerKm) {
        public static VehicleResponse from(Vehicle v) {
            return new VehicleResponse(v.getId(), v.getRegistrationNumber(), v.getMake(), v.getModel(), v.getYear(),
                    v.getCategory().name(), v.getDailyRate(), v.getStatus().name(), v.getOdometerKm());
        }
    }
}
