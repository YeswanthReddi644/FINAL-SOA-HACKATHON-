package com.driveease.booking.model;

import java.util.EnumSet;
import java.util.Set;

/** RESERVED -> ACTIVE -> COMPLETED, or RESERVED -> CANCELLED. */
public enum BookingStatus {
    RESERVED, ACTIVE, COMPLETED, CANCELLED;

    /** Statuses that hold a vehicle for their date range (and therefore block overlapping bookings). */
    public static final Set<BookingStatus> BLOCKING = EnumSet.of(RESERVED, ACTIVE);
}
