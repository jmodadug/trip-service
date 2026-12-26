package com.rideapp.trip.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A ride as the rider or the driver sees it. pin is only sent to the rider (they show it to the driver);
 * driverEarnings and platformFee only to the driver. cancellationFee is set when the rider cancelled late. Empty fields are left out of the JSON.
 */
public record RideResponse(UUID id, String status, String rideType, Location pickup, Location dropoff,
                           BigDecimal distanceMiles, BigDecimal durationMinutes, FareBreakdown fare,
                           UUID riderId, UUID driverId, String pin, BigDecimal driverEarnings,
                           BigDecimal platformFee, BigDecimal cancellationFee, String cancelledBy,
                           String cancelReason,
                           Instant requestedAt, Instant acceptedAt, Instant arrivedAt, Instant startedAt,
                           Instant completedAt, Instant cancelledAt) {

    /** Never print the PIN into logs. */
    @Override
    public String toString() {
        return "RideResponse[id=" + id + ", status=" + status + ", rideType=" + rideType + "]";
    }
}
