package com.rideapp.trip.entity;

import com.rideapp.trip.enums.DriverPlan;
import com.rideapp.trip.enums.RideType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The late-cancellation rule: free until 3 minutes after a driver accepts, then the fee applies. */
class RideTest {

    private static final Duration FREE_WINDOW = Duration.ofMinutes(3);
    private static final Instant ACCEPTED_AT = Instant.parse("2026-12-26T18:00:00Z");

    private static Ride newRide() {
        return Ride.builder().quoteId(UUID.randomUUID()).riderId(UUID.randomUUID())
                .rideType(RideType.STANDARD).pinCode("1234").build();
    }

    @Test
    void freeBeforeADriverAccepts() {
        assertThat(newRide().isLateCancel(FREE_WINDOW, ACCEPTED_AT.plus(Duration.ofHours(1)))).isFalse();
    }

    @Test
    void freeWithinThreeMinutesOfAccepting() {
        Ride ride = newRide();
        ride.accept(UUID.randomUUID(), DriverPlan.PRO, ACCEPTED_AT);
        assertThat(ride.isLateCancel(FREE_WINDOW, ACCEPTED_AT.plus(Duration.ofMinutes(2)))).isFalse();
        assertThat(ride.isLateCancel(FREE_WINDOW, ACCEPTED_AT.plus(FREE_WINDOW))).isFalse();
    }

    @Test
    void lateAfterThreeMinutesEvenWhenTheDriverHasArrived() {
        Ride ride = newRide();
        ride.accept(UUID.randomUUID(), DriverPlan.PRO, ACCEPTED_AT);
        ride.arrive(ACCEPTED_AT.plus(Duration.ofMinutes(4)));
        assertThat(ride.isLateCancel(FREE_WINDOW, ACCEPTED_AT.plus(Duration.ofMinutes(5)))).isTrue();
    }

    @Test
    void lateCancelRecordsTheFeeAndTheSplit() {
        Ride ride = newRide();
        ride.accept(UUID.randomUUID(), DriverPlan.COMMISSION, ACCEPTED_AT);
        ride.cancelByRider("Changed plans", ACCEPTED_AT.plus(Duration.ofMinutes(5)),
                new BigDecimal("5.00"), new BigDecimal("4.20"));
        assertThat(ride.getCancellationFee()).isEqualByComparingTo("5.00");
        assertThat(ride.getDriverEarnings()).isEqualByComparingTo("4.20");
        assertThat(ride.getPlatformFee()).isEqualByComparingTo("0.80");
    }
}
