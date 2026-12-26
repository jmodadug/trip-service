package com.rideapp.trip.integration.route;

import java.math.BigDecimal;

/** Road distance and drive time for a trip. */
public record RouteEstimate(BigDecimal miles, BigDecimal minutes) {
}
