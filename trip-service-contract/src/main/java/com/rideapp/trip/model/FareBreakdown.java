package com.rideapp.trip.model;

import java.math.BigDecimal;

/**
 * Every part of the price, as shown on the receipt. total = baseFare + distanceFare + timeFare
 * + rideTypeAdjustment + surgeAmount + minimumFareAdjustment + bookingFee + airportFee.
 */
public record FareBreakdown(BigDecimal baseFare, BigDecimal distanceFare, BigDecimal timeFare,
                            BigDecimal rideTypeAdjustment, BigDecimal surgeMultiplier, BigDecimal surgeAmount,
                            BigDecimal minimumFareAdjustment, BigDecimal bookingFee, BigDecimal airportFee,
                            BigDecimal total, String currency) {
}
