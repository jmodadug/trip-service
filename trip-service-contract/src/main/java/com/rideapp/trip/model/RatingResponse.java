package com.rideapp.trip.model;

import java.time.Instant;
import java.util.UUID;

/** A rating one side gave the other (raterRole RIDER rated the driver, DRIVER rated the rider). */
public record RatingResponse(UUID id, UUID rideId, String raterRole, int stars, String comment, Instant createdAt) {
}
