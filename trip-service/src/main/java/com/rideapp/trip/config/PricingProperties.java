package com.rideapp.trip.config;

import com.rideapp.trip.enums.RideType;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Fare settings under app.pricing in application.yml. All money in {@code currency}.
 *
 * @param currency            e.g. USD
 * @param baseFare            charged on every ride
 * @param perMile             per mile of the route
 * @param perMinute           per minute of the trip
 * @param minimumFare         lowest fare before fees
 * @param bookingFee          added to every ride
 * @param surgeMultiplier     current demand multiplier (1.0 = no surge) until dispatch sets it per area
 * @param maxSurgeMultiplier  surge is never higher than this
 * @param rideTypeMultipliers price multiplier per ride type (STANDARD = 1.0)
 * @param quoteTtl            how long a quoted price can be booked
 * @param airports            airports that charge a fee for rideshare pickups or drop-offs
 * @param longPickup          extra the rider pays when the driver has a long way to the pickup
 */
@ConfigurationProperties("app.pricing")
public record PricingProperties(String currency, BigDecimal baseFare, BigDecimal perMile, BigDecimal perMinute,
                                BigDecimal minimumFare, BigDecimal bookingFee,
                                BigDecimal surgeMultiplier, BigDecimal maxSurgeMultiplier,
                                Map<RideType, BigDecimal> rideTypeMultipliers, Duration quoteTtl,
                                List<Airport> airports, LongPickup longPickup) {

    /**
     * An airport that charges rideshare companies per trip, as a circle around it. The rider pays the airport's
     * pickupFee when the ride starts inside the circle and its dropoffFee when it ends there (0 = no fee).
     * The money goes to the airport: not to the driver, not to the platform. To add an airport, add it here
     * in application.yml with the fees it charges; no code changes.
     */
    public record Airport(String code, double lat, double lng, double radiusMiles, BigDecimal pickupFee,
                          BigDecimal dropoffFee) {
    }

    /**
     * Long pickup fee: the rider pays perMinute for every minute of the driver's drive to the pickup beyond
     * freeMinutes. It all goes to the driver. Applied once the geo service gives real pickup times.
     */
    public record LongPickup(int freeMinutes, BigDecimal perMinute) {
    }
}
