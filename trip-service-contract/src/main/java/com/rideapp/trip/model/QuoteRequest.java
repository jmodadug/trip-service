package com.rideapp.trip.model;

import com.rideapp.trip.enums.RideType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Body of POST /v1/quotes: where from, where to, which ride type. No login needed to see a price. */
public record QuoteRequest(@NotNull @Valid Location pickup, @NotNull @Valid Location dropoff,
                           @NotNull RideType rideType) {
}
