package com.rideapp.trip.model;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Body of POST /v1/rides: the quote the rider accepted. */
public record BookRideRequest(@NotNull UUID quoteId) {
}
