package com.rideapp.trip.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where the other RideApp services are, under app.services in application.yml.
 *
 * @param accountServiceUrl account-service: riders, drivers, approval and plans
 */
@ConfigurationProperties("app.services")
public record ServicesProperties(String accountServiceUrl) {
}
