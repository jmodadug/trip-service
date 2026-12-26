package com.rideapp.trip.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Ride settings under app.rides in application.yml.
 *
 * @param pinDigits length of the PIN the rider shows the driver before the trip starts
 */
@ConfigurationProperties("app.rides")
public record RideProperties(int pinDigits) {
}
