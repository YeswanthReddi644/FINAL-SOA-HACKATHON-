package com.driveease.booking.service;

import com.driveease.booking.client.VehicleDto;
import com.driveease.booking.client.VehicleGateway;
import com.driveease.booking.dto.Dtos.BookingResponse;
import com.driveease.booking.dto.Dtos.CreateBookingRequest;
import com.driveease.booking.dto.Dtos.ReturnRequest;
import com.driveease.booking.exception.ApiException;
import com.driveease.booking.model.Booking;
import com.driveease.booking.model.BookingStatus;
import com.driveease.booking.repository.BookingRepository;
import com.driveease.booking.security.AuthUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BookingService {

    private final BookingRepository repo;
    private final VehicleGateway vehicles;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final BigDecimal lateFeeMultiplier;

    /** One lock per vehicle so two concurrent requests can't both pass the overlap check (single-instance only). */
    private final ConcurrentHashMap<Long, Object> vehicleLocks = new ConcurrentHashMap<>();

    public BookingService(BookingRepository repo, VehicleGateway vehicles, Clock clock,
                          PlatformTransactionManager txManager,
                          @Value("${booking.late-fee-multiplier:1.5}") BigDecimal lateFeeMultiplier) {
        this.repo = repo;
        this.vehicles = vehicles;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
        this.lateFeeMultiplier = lateFeeMultiplier;
    }

    // ------------------------------------------------------------------ create

    public BookingResponse create(AuthUser user, CreateBookingRequest req) {
        LocalDate today = LocalDate.now(clock);
        validateRange(req.startDate(), req.endDate(), today);

        // Inter-service call: is the vehicle real and in a bookable state?
        VehicleDto vehicle = vehicles.getVehicle(req.vehicleId());
        if (!isBookable(vehicle)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Vehicle is not available for booking (status: " + vehicle.status() + ")");
        }

        long days = ChronoUnit.DAYS.between(req.startDate(), req.endDate());
        BigDecimal estimate = vehicle.dailyRate().multiply(BigDecimal.valueOf(days)).setScale(2, RoundingMode.HALF_UP);

        synchronized (vehicleLocks.computeIfAbsent(req.vehicleId(), k -> new Object())) {
            Booking saved = tx.execute(status -> {
                if (repo.existsOverlap(req.vehicleId(), req.startDate(), req.endDate(), BookingStatus.BLOCKING)) {
                    throw new ApiException(HttpStatus.CONFLICT, "Vehicle is already booked for the selected dates");
                }
                Booking b = new Booking();
                b.setVehicleId(req.vehicleId());
                b.setUserId(user.userId());
                b.setUsername(user.username());
                b.setStartDate(req.startDate());
                b.setEndDate(req.endDate());
                b.setDailyRate(vehicle.dailyRate());
                b.setEstimatedAmount(estimate);
                b.setStatus(BookingStatus.RESERVED);
                return repo.save(b);
            });
            return BookingResponse.from(saved);
        }
    }

    // ------------------------------------------------------------------- read

    @Transactional(readOnly = true)
    public List<BookingResponse> list(AuthUser user) {
        List<Booking> found = user.isAdmin() ? repo.findAllByOrderByCreatedAtDesc()
                : repo.findByUserIdOrderByCreatedAtDesc(user.userId());
        return found.stream().map(BookingResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BookingResponse get(Long id, AuthUser user) {
        Booking b = find(id);
        assertCanAccess(b, user);
        return BookingResponse.from(b);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> forVehicle(Long vehicleId) {
        return repo.findByVehicleIdOrderByStartDateDesc(vehicleId).stream().map(BookingResponse::from).toList();
    }

    /** Vehicles that are bookable AND free for the whole [start, end) range. */
    @Transactional(readOnly = true)
    public List<VehicleDto> availability(LocalDate start, LocalDate end, String category) {
        validateRange(start, end, LocalDate.now(clock));
        List<VehicleDto> fleet = vehicles.listVehicles(category);
        Set<Long> booked = new HashSet<>(repo.findBookedVehicleIds(start, end, BookingStatus.BLOCKING));
        return fleet.stream().filter(BookingService::isBookable).filter(v -> !booked.contains(v.id())).toList();
    }

    // -------------------------------------------------------------- lifecycle

    /** Staff hands over the keys: RESERVED -> ACTIVE and the vehicle becomes RENTED. */
    @Transactional
    public BookingResponse pickup(Long id) {
        Booking b = find(id);
        if (b.getStatus() != BookingStatus.RESERVED) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Only RESERVED bookings can be picked up (current: " + b.getStatus() + ")");
        }
        LocalDate today = LocalDate.now(clock);
        if (today.isBefore(b.getStartDate())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Pickup is not allowed before the start date (" + b.getStartDate() + ")");
        }
        if (!today.isBefore(b.getEndDate())) {
            throw new ApiException(HttpStatus.CONFLICT, "The booking period has already ended");
        }
        VehicleDto vehicle = vehicles.getVehicle(b.getVehicleId());
        if (!"AVAILABLE".equals(vehicle.status())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Vehicle is not ready for pickup (status: " + vehicle.status() + ")");
        }
        vehicles.updateStatus(b.getVehicleId(), "RENTED", null);
        b.setStatus(BookingStatus.ACTIVE);
        return BookingResponse.from(repo.save(b));
    }

    /**
     * Vehicle comes back: ACTIVE -> COMPLETED, late fee computed, vehicle goes back to AVAILABLE
     * (or MAINTENANCE if staff flagged damage).
     */
    @Transactional
    public BookingResponse returnVehicle(Long id, ReturnRequest req) {
        Booking b = find(id);
        if (b.getStatus() != BookingStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Only ACTIVE bookings can be returned (current: " + b.getStatus() + ")");
        }
        LocalDate today = LocalDate.now(clock);
        long lateDays = Math.max(0, ChronoUnit.DAYS.between(b.getEndDate(), today));
        BigDecimal lateFee = b.getDailyRate().multiply(lateFeeMultiplier)
                .multiply(BigDecimal.valueOf(lateDays)).setScale(2, RoundingMode.HALF_UP);

        boolean needsMaintenance = req != null && Boolean.TRUE.equals(req.needsMaintenance());
        Integer odometer = req == null ? null : req.endOdometerKm();
        vehicles.updateStatus(b.getVehicleId(), needsMaintenance ? "MAINTENANCE" : "AVAILABLE", odometer);

        b.setActualReturnDate(today);
        b.setLateFee(lateFee);
        b.setFinalAmount(b.getEstimatedAmount().add(lateFee));
        b.setStatus(BookingStatus.COMPLETED);
        return BookingResponse.from(repo.save(b));
    }

    /** Only not-yet-picked-up reservations can be cancelled (by their owner or an admin). */
    @Transactional
    public BookingResponse cancel(Long id, AuthUser user) {
        Booking b = find(id);
        assertCanAccess(b, user);
        if (b.getStatus() != BookingStatus.RESERVED) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Only RESERVED bookings can be cancelled (current: " + b.getStatus() + ")");
        }
        b.setStatus(BookingStatus.CANCELLED);
        return BookingResponse.from(repo.save(b));
    }

    // ---------------------------------------------------------------- helpers

    private Booking find(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking " + id + " not found"));
    }

    private static void assertCanAccess(Booking b, AuthUser user) {
        if (!user.isAdmin() && !b.getUserId().equals(user.userId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only access your own bookings");
        }
    }

    private static void validateRange(LocalDate start, LocalDate end, LocalDate today) {
        if (start.isBefore(today)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Start date cannot be in the past");
        }
        if (!end.isAfter(start)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "End date must be after start date");
        }
    }

    /** A rented vehicle can still be reserved for future dates; one in maintenance or retired cannot. */
    private static boolean isBookable(VehicleDto v) {
        return "AVAILABLE".equals(v.status()) || "RENTED".equals(v.status());
    }
}
