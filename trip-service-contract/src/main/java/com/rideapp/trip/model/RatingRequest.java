package com.rideapp.trip.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 1 to 5 stars and an optional comment, after a completed ride. */
public record RatingRequest(@NotNull @Min(1) @Max(5) Integer stars, @Size(max = 500) String comment) {
}
