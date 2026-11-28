package com.driveease.vehicle.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Vehicle lifecycle state machine.
 *
 *   AVAILABLE   -> RENTED | MAINTENANCE | RETIRED
 *   RENTED      -> AVAILABLE (returned) | MAINTENANCE (returned damaged)
 *   MAINTENANCE -> AVAILABLE | RETIRED
 *   RETIRED     -> (terminal)
 */
public enum VehicleStatus {
    AVAILABLE, RENTED, MAINTENANCE, RETIRED;

    public Set<VehicleStatus> allowedNext() {
        return switch (this) {
            case AVAILABLE -> EnumSet.of(RENTED, MAINTENANCE, RETIRED);
            case RENTED -> EnumSet.of(AVAILABLE, MAINTENANCE);
            case MAINTENANCE -> EnumSet.of(AVAILABLE, RETIRED);
            case RETIRED -> EnumSet.noneOf(VehicleStatus.class);
        };
    }

    public boolean canTransitionTo(VehicleStatus next) {
        return allowedNext().contains(next);
    }
}
