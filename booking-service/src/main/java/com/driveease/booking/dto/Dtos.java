package com.driveease.booking.dto;

import com.driveease.booking.model.Booking;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class Dtos {
    private Dtos() {}

    public record CreateBookingRequest(@NotNull Long vehicleId, @NotNull LocalDate startDate, @NotNull LocalDate endDate) {}

    /** Both fields optional: the vehicle is marked MAINTENANCE if needsMaintenance is true, otherwise AVAILABLE. */
    public record ReturnRequest(@Min(0) Integer endOdometerKm, Boolean needsMaintenance) {}

    public record BookingResponse(Long id, Long vehicleId, Long userId, String username,
                                  LocalDate startDate, LocalDate endDate, LocalDate actualReturnDate,
                                  String status, BigDecimal dailyRate, BigDecimal estimatedAmount,
                                  BigDecimal lateFee, BigDecimal finalAmount, Instant createdAt) {
        public static BookingResponse from(Booking b) {
            return new BookingResponse(b.getId(), b.getVehicleId(), b.getUserId(), b.getUsername(),
                    b.getStartDate(), b.getEndDate(), b.getActualReturnDate(), b.getStatus().name(),
                    b.getDailyRate(), b.getEstimatedAmount(), b.getLateFee(), b.getFinalAmount(), b.getCreatedAt());
        }
    }
}
