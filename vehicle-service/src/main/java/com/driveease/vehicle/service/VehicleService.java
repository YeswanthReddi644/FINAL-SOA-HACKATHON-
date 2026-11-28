package com.driveease.vehicle.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.driveease.vehicle.dto.Dtos.StatusUpdateRequest;
import com.driveease.vehicle.dto.Dtos.VehicleRequest;
import com.driveease.vehicle.exception.ApiException;
import com.driveease.vehicle.model.Category;
import com.driveease.vehicle.model.Vehicle;
import com.driveease.vehicle.model.VehicleStatus;
import com.driveease.vehicle.repository.VehicleRepository;

@Service
public class VehicleService {

    private final VehicleRepository repo;

    public VehicleService(VehicleRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<Vehicle> search(VehicleStatus status, Category category) {
        if (status != null && category != null) return repo.findByStatusAndCategoryOrderById(status, category);
        if (status != null) return repo.findByStatusOrderById(status);
        if (category != null) return repo.findByCategoryOrderById(category);
        return repo.findAllByOrderById();
    }
    @Transactional(readOnly = true)
    public List<Vehicle> searchAvailableForPassengers(Integer passengers) {
        if (passengers == null || passengers < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Passenger count must be at least 1");
        }

        return repo.findByStatusAndSeatingCapacityGreaterThanEqualOrderById(
                VehicleStatus.AVAILABLE, passengers);
    }

    @Transactional(readOnly = true)
    public Vehicle get(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Vehicle " + id + " not found"));
    }

    @Transactional
    public Vehicle create(VehicleRequest req) {
        if (repo.existsByRegistrationNumberIgnoreCase(req.registrationNumber())) {
            throw new ApiException(HttpStatus.CONFLICT, "Registration number already exists");
        }
        Vehicle v = new Vehicle();
        apply(v, req);
        v.setStatus(VehicleStatus.AVAILABLE);
        return repo.save(v);
    }

    @Transactional
    public Vehicle update(Long id, VehicleRequest req) {
        Vehicle v = get(id);
        if (!v.getRegistrationNumber().equalsIgnoreCase(req.registrationNumber())
                && repo.existsByRegistrationNumberIgnoreCase(req.registrationNumber())) {
            throw new ApiException(HttpStatus.CONFLICT, "Registration number already exists");
        }
        apply(v, req);
        return repo.save(v);
    }

    @Transactional
    public void delete(Long id) {
        Vehicle v = get(id);
        if (v.getStatus() == VehicleStatus.RENTED) {
            throw new ApiException(HttpStatus.CONFLICT, "Cannot delete a vehicle that is currently rented");
        }
        repo.delete(v);
    }

    /**
     * Applies a validated lifecycle transition. Setting the current status again is a no-op so callers
     * (e.g. booking-service retries) are idempotent.
     */
    @Transactional
    public Vehicle changeStatus(Long id, StatusUpdateRequest req) {
        Vehicle v = get(id);
        if (req.odometerKm() != null) {
            if (req.odometerKm() < v.getOdometerKm()) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Odometer cannot go backwards (current " + v.getOdometerKm() + " km)");
            }
            v.setOdometerKm(req.odometerKm());
        }
        if (v.getStatus() != req.status()) {
            if (!v.getStatus().canTransitionTo(req.status())) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Invalid status transition " + v.getStatus() + " -> " + req.status());
            }
            v.setStatus(req.status());
        }
        return repo.save(v);
    }

    private static void apply(Vehicle v, VehicleRequest req) {
        v.setRegistrationNumber(req.registrationNumber().trim().toUpperCase());
        v.setMake(req.make().trim());
        v.setModel(req.model().trim());
        v.setYear(req.year());
        v.setCategory(req.category());
        v.setDailyRate(req.dailyRate());

        if (req.odometerKm() != null) {
            v.setOdometerKm(req.odometerKm());
        }
        if (req.ratePerKm() != null) {
            v.setRatePerKm(req.ratePerKm());
        }
        if (req.seatingCapacity() != null) {
            v.setSeatingCapacity(req.seatingCapacity());
        }
    }
}
