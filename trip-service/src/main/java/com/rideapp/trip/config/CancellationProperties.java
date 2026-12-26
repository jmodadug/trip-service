package com.rideapp.trip.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;

/**
 * Rider cancellation fee under app.cancellation in application.yml.
 *
 * @param fee        what the rider pays for cancelling late
 * @param freeWindow cancelling within this time after a driver accepts is free; after it, the fee applies.
 *                   Cancelling before any driver accepts is always free.
 */
@ConfigurationProperties("app.cancellation")
public record CancellationProperties(BigDecimal fee, Duration freeWindow) {
}
