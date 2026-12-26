package com.rideapp.trip.service;

import com.rideapp.trip.config.CancellationProperties;
import com.rideapp.trip.config.EarningsProperties;
import com.rideapp.trip.config.PricingProperties;
import com.rideapp.trip.enums.DriverPlan;
import com.rideapp.trip.enums.RideType;
import com.rideapp.trip.exception.ApiException;
import com.rideapp.trip.model.FareBreakdown;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The fare formula, in one place. Every part is rounded to cents and the total is the sum of the parts,
 * so the receipt always adds up.
 *
 * <pre>
 * trip      = (baseFare + perMile × miles + perMinute × minutes) × rideTypeMultiplier
 * surge     = trip × (surgeMultiplier − 1), surge capped at maxSurgeMultiplier
 * fare      = max(trip + surge, minimumFare)
 * total     = fare + bookingFee + airportFee (airport pickups/drop-offs only)
 * </pre>
 *
 * Driver earnings: PRO drivers get the whole total; COMMISSION drivers get the fare minus commissionRate,
 * and the platform keeps the commission plus the fees.
 */
@Component
@RequiredArgsConstructor
public class PricingCalculator {

    private final PricingProperties pricing;
    private final EarningsProperties earnings;
    private final CancellationProperties cancellation;

    public FareBreakdown fare(RideType rideType, BigDecimal miles, BigDecimal minutes, boolean airport) {
        BigDecimal multiplier = pricing.rideTypeMultipliers().get(rideType);
        if (multiplier == null) {
            throw ApiException.badRequest("This ride type isn't available");
        }
        BigDecimal base = money(pricing.baseFare());
        BigDecimal distance = money(pricing.perMile().multiply(miles));
        BigDecimal time = money(pricing.perMinute().multiply(minutes));
        BigDecimal standardTrip = base.add(distance).add(time);
        BigDecimal rideTypeAdjustment = money(standardTrip.multiply(multiplier)).subtract(standardTrip);
        BigDecimal trip = standardTrip.add(rideTypeAdjustment);

        BigDecimal surgeMultiplier = surgeMultiplier();
        BigDecimal surge = money(trip.multiply(surgeMultiplier.subtract(BigDecimal.ONE)));

        BigDecimal minimum = money(pricing.minimumFare());
        BigDecimal minimumAdjustment = trip.add(surge).compareTo(minimum) < 0
                ? minimum.subtract(trip.add(surge)) : zero();

        BigDecimal booking = money(pricing.bookingFee());
        BigDecimal airportFee = airport ? money(pricing.airportFee()) : zero();
        BigDecimal total = trip.add(surge).add(minimumAdjustment).add(booking).add(airportFee);

        return new FareBreakdown(base, distance, time, rideTypeAdjustment, surgeMultiplier, surge,
                minimumAdjustment, booking, airportFee, total, pricing.currency());
    }

    /**
     * What the driver earns from a ride. PRO drivers get everything the rider paid: the fare and the fees.
     * COMMISSION drivers get the fare minus commissionRate; the platform keeps the commission and the fees.
     */
    public BigDecimal driverEarnings(BigDecimal fareBeforeFees, BigDecimal fees, DriverPlan plan) {
        if (plan == DriverPlan.PRO) {
            return money(fareBeforeFees).add(money(fees));
        }
        BigDecimal commission = money(fareBeforeFees.multiply(earnings.commissionRate()));
        return money(fareBeforeFees).subtract(commission);
    }

    /** The late-cancellation fee the rider pays. */
    public BigDecimal cancellationFee() {
        return money(cancellation.fee());
    }

    /**
     * What the driver earns from a late-cancellation fee: PRO drivers get all of it, COMMISSION drivers
     * the fee minus commissionRate.
     */
    public BigDecimal cancellationEarnings(BigDecimal fee, DriverPlan plan) {
        return driverEarnings(fee, BigDecimal.ZERO, plan);
    }

    /**
     * Long pickup fee for the driver's drive to the pickup: perMinute for each minute beyond freeMinutes,
     * paid by the rider and earned in full by the driver. Zero for short pickups.
     */
    public BigDecimal longPickupFee(BigDecimal pickupMinutes) {
        BigDecimal extra = pickupMinutes.subtract(BigDecimal.valueOf(pricing.longPickup().freeMinutes()));
        if (extra.signum() <= 0) {
            return zero();
        }
        return money(extra.multiply(pricing.longPickup().perMinute()));
    }

    /** Current surge, never below 1.0 and never above the cap. */
    BigDecimal surgeMultiplier() {
        BigDecimal surge = pricing.surgeMultiplier().max(BigDecimal.ONE).min(pricing.maxSurgeMultiplier());
        return surge.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
}
