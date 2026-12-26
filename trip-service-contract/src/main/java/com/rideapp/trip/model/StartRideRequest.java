package com.rideapp.trip.model;

import jakarta.validation.constraints.NotBlank;

/** The driver types the PIN the rider shows them, so the right person gets in the right car. */
public record StartRideRequest(@NotBlank String pin) {

    /** Never print the PIN into logs. */
    @Override
    public String toString() {
        return "StartRideRequest[pin=****]";
    }
}
