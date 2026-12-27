package com.rideapp.trip.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Ride settings under app.rides in application.yml.
 *
 * @param pinDigits    length of the PIN the rider shows the driver before the trip starts
 * @param maxTripMiles longest trip that can be priced and booked (by road); longer ones are refused
 */
@ConfigurationProperties("app.rides")
public record RideProperties(int pinDigits, BigDecimal maxTripMiles) {
}
