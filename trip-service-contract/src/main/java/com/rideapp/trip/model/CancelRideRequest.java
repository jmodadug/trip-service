package com.rideapp.trip.model;

import jakarta.validation.constraints.Size;

/** Optional reason when cancelling a ride. */
public record CancelRideRequest(@Size(max = 300) String reason) {
}
