
package com.driveease.booking.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.driveease.booking.model.Booking;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public final class Dtos {
    private Dtos() {}

    public record CreateBookingRequest(
            @NotNull Long vehicleId,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            String source,
            String destination,
            @DecimalMin("0.01") BigDecimal distanceKm,
            @Min(1) Integer passengers,
            Boolean requiresDriver) {

        public CreateBookingRequest(Long vehicleId, LocalDate startDate, LocalDate endDate) {
            this(vehicleId, startDate, endDate, null, null, null, null, null);
        }
    }

    /** Both fields optional: the vehicle is marked MAINTENANCE if needsMaintenance is true, otherwise AVAILABLE. */
    public record ReturnRequest(@Min(0) Integer endOdometerKm, Boolean needsMaintenance) {}

    public record BookingResponse(
            Long id, Long vehicleId, Long userId, String username,
            LocalDate startDate, LocalDate endDate, LocalDate actualReturnDate,
            String status, BigDecimal dailyRate, BigDecimal estimatedAmount,
            BigDecimal lateFee, BigDecimal finalAmount, Instant createdAt,
            String source, String destination, BigDecimal distanceKm,
            BigDecimal distanceCharge, Integer passengers,
            Boolean requiresDriver, Long assignedDriverId) {

        public static BookingResponse from(Booking b) {
            return new BookingResponse(
                    b.getId(), b.getVehicleId(), b.getUserId(), b.getUsername(),
                    b.getStartDate(), b.getEndDate(), b.getActualReturnDate(),
                    b.getStatus().name(), b.getDailyRate(), b.getEstimatedAmount(),
                    b.getLateFee(), b.getFinalAmount(), b.getCreatedAt(),
                    b.getSource(), b.getDestination(), b.getDistanceKm(),
                    b.getDistanceCharge(), b.getPassengers(),
                    b.getRequiresDriver(), b.getAssignedDriverId());
        }
    }
}
