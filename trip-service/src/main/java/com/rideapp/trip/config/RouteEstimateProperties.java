package com.rideapp.trip.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Distance and time estimate until the geo service (Google Routes) is built, under app.route-estimate.
 *
 * @param roadFactor        straight-line distance times this ≈ road distance, e.g. 1.3
 * @param averageSpeedMph   average city speed for the time estimate
 * @param minimumMiles      shorter trips are refused (pickup and drop-off are the same place)
 */
@ConfigurationProperties("app.route-estimate")
public record RouteEstimateProperties(double roadFactor, double averageSpeedMph, double minimumMiles) {
}
