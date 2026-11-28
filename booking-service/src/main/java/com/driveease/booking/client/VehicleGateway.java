package com.driveease.booking.client;

import com.driveease.booking.exception.ApiException;
import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Thin wrapper over {@link VehicleClient} that translates remote failures into meaningful API errors, so a
 * vehicle-service outage surfaces as a clean 503 instead of a stack trace.
 */
@Component
public class VehicleGateway {

    private final VehicleClient client;

    public VehicleGateway(VehicleClient client) {
        this.client = client;
    }

    public VehicleDto getVehicle(Long id) {
        try {
            return client.getVehicle(id);
        } catch (FeignException e) {
            throw translate(e, id);
        } catch (RuntimeException e) {
            throw unavailable();
        }
    }

    public List<VehicleDto> listVehicles(String category) {
        try {
            return client.listVehicles(category);
        } catch (FeignException e) {
            throw translate(e, null);
        } catch (RuntimeException e) {
            throw unavailable();
        }
    }

    public VehicleDto updateStatus(Long id, String status, Integer odometerKm) {
        try {
            return client.updateStatus(id, new VehicleStatusUpdate(status, odometerKm));
        } catch (FeignException e) {
            throw translate(e, id);
        } catch (RuntimeException e) {
            throw unavailable();
        }
    }

    private static ApiException translate(FeignException e, Long vehicleId) {
        int s = e.status();
        if (s == 404) {
            return new ApiException(HttpStatus.NOT_FOUND, "Vehicle " + vehicleId + " not found");
        }
        if (s == 400 || s == 409) {
            return new ApiException(HttpStatus.valueOf(s), "Vehicle service rejected the request");
        }
        return unavailable();
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Vehicle service is currently unavailable");
    }
}
