package com.rideapp.trip.enums;

import java.util.Set;

/**
 * A ride's life: REQUESTED → ACCEPTED → DRIVER_ARRIVED → IN_PROGRESS → COMPLETED.
 * The rider can cancel until the trip starts; a driver who cancels puts the ride back to REQUESTED.
 */
public enum RideStatus {
    REQUESTED, ACCEPTED, DRIVER_ARRIVED, IN_PROGRESS, COMPLETED, CANCELLED;

    /** Rides that still need someone: a rider or driver may only have one of these at a time. */
    public static final Set<RideStatus> ACTIVE = Set.of(REQUESTED, ACCEPTED, DRIVER_ARRIVED, IN_PROGRESS);
}
