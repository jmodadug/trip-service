package com.rideapp.trip.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Driver earnings under app.earnings in application.yml.
 *
 * @param commissionRate share of the fare (before fees) the platform keeps from COMMISSION-plan drivers,
 *                       e.g. 0.16; the platform also keeps the booking fee. PRO-plan drivers pay a
 *                       subscription instead and get the fare and the booking fee. Airport fees go to the airport.
 */
@ConfigurationProperties("app.earnings")
public record EarningsProperties(BigDecimal commissionRate) {
}
