package com.rideapp.trip.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** An upfront price. Book it with its id before expiresAt; the rider pays exactly this total. */
public record QuoteResponse(UUID id, String rideType, BigDecimal distanceMiles, BigDecimal durationMinutes,
                            FareBreakdown fare, Instant expiresAt) {
}
