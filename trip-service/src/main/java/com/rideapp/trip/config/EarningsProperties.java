package com.rideapp.trip.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Driver earnings under app.earnings in application.yml.
 *
 * @param commissionRate share of the fare (before fees) the platform keeps from COMMISSION-plan drivers,
 *                       e.g. 0.16. PRO-plan drivers ($50/month) keep the whole fare.
 */
@ConfigurationProperties("app.earnings")
public record EarningsProperties(BigDecimal commissionRate) {
}
