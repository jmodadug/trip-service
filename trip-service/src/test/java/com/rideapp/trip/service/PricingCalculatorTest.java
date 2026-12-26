package com.rideapp.trip.service;

import com.rideapp.trip.config.CancellationProperties;
import com.rideapp.trip.config.EarningsProperties;
import com.rideapp.trip.config.PricingProperties;
import com.rideapp.trip.enums.DriverPlan;
import com.rideapp.trip.enums.RideType;
import com.rideapp.trip.model.FareBreakdown;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The fare formula with the real rates: $2 base, $1.40/mile, $0.25/min, $7.50 minimum, $2 booking, $2 airport. */
class PricingCalculatorTest {

    private static PricingCalculator calculator(String surge) {
        PricingProperties pricing = new PricingProperties("USD", new BigDecimal("2.00"), new BigDecimal("1.40"),
                new BigDecimal("0.25"), new BigDecimal("7.50"), new BigDecimal("2.00"),
                new BigDecimal(surge), new BigDecimal("1.5"),
                Map.of(RideType.SHARED, new BigDecimal("0.80"), RideType.STANDARD, BigDecimal.ONE,
                        RideType.MINI_SUV, new BigDecimal("1.20"), RideType.SUV, new BigDecimal("1.50")),
                Duration.ofMinutes(5), List.of(), new PricingProperties.LongPickup(10, new BigDecimal("0.25")));
        return new PricingCalculator(pricing, new EarningsProperties(new BigDecimal("0.16")),
                new CancellationProperties(new BigDecimal("5.00"), Duration.ofMinutes(3)));
    }

    private static final BigDecimal NO_AIRPORT = BigDecimal.ZERO;
    private static final PricingProperties.Airport XNA = new PricingProperties.Airport("XNA", 36.2819, -94.3068, 1.5,
            new BigDecimal("2.00"), new BigDecimal("3.00"));
    private static final PricingProperties.Airport FREE = new PricingProperties.Airport("FREE", 0, 0, 1,
            BigDecimal.ZERO, BigDecimal.ZERO);

    private static BigDecimal usd(String amount) {
        return new BigDecimal(amount);
    }

    @Test
    void standardFiveMilesFifteenMinutes() {
        FareBreakdown f = calculator("1.0").fare(RideType.STANDARD, usd("5"), usd("15"), NO_AIRPORT);
        assertThat(f.baseFare()).isEqualByComparingTo("2.00");
        assertThat(f.distanceFare()).isEqualByComparingTo("7.00");
        assertThat(f.timeFare()).isEqualByComparingTo("3.75");
        assertThat(f.rideTypeAdjustment()).isEqualByComparingTo("0.00");
        assertThat(f.surgeAmount()).isEqualByComparingTo("0.00");
        assertThat(f.minimumFareAdjustment()).isEqualByComparingTo("0.00");
        assertThat(f.bookingFee()).isEqualByComparingTo("2.00");
        assertThat(f.total()).isEqualByComparingTo("14.75");   // 12.75 + 2.00 booking
    }

    @Test
    void shortTripPaysTheMinimumFare() {
        FareBreakdown f = calculator("1.0").fare(RideType.STANDARD, usd("1"), usd("3"), NO_AIRPORT);
        // 2.00 + 1.40 + 0.75 = 4.15 → raised to 7.50
        assertThat(f.minimumFareAdjustment()).isEqualByComparingTo("3.35");
        assertThat(f.total()).isEqualByComparingTo("9.50");
    }

    @Test
    void rideTypeMultiplier() {
        FareBreakdown f = calculator("1.0").fare(RideType.SUV, usd("5"), usd("15"), NO_AIRPORT);
        assertThat(f.rideTypeAdjustment()).isEqualByComparingTo("6.38");   // 12.75 × 1.5 = 19.13
        assertThat(f.total()).isEqualByComparingTo("21.13");
    }

    @Test
    void surgeAndItsCap() {
        FareBreakdown surge = calculator("1.3").fare(RideType.STANDARD, usd("5"), usd("15"), NO_AIRPORT);
        assertThat(surge.surgeAmount()).isEqualByComparingTo("3.83");     // 12.75 × 0.3
        assertThat(surge.total()).isEqualByComparingTo("18.58");

        FareBreakdown capped = calculator("2.0").fare(RideType.STANDARD, usd("5"), usd("15"), NO_AIRPORT);
        assertThat(capped.surgeMultiplier()).isEqualByComparingTo("1.50");
        assertThat(capped.surgeAmount()).isEqualByComparingTo("6.38");
    }

    @Test
    void airportFee() {
        FareBreakdown f = calculator("1.0").fare(RideType.STANDARD, usd("5"), usd("15"), usd("2.00"));
        assertThat(f.airportFee()).isEqualByComparingTo("2.00");
        assertThat(f.total()).isEqualByComparingTo("16.75");
    }

    @Test
    void partsAlwaysAddUpToTheTotal() {
        FareBreakdown f = calculator("1.37").fare(RideType.MINI_SUV, usd("7.33"), usd("21.7"), usd("2.00"));
        BigDecimal sum = f.baseFare().add(f.distanceFare()).add(f.timeFare()).add(f.rideTypeAdjustment())
                .add(f.surgeAmount()).add(f.minimumFareAdjustment()).add(f.bookingFee()).add(f.airportFee());
        assertThat(sum).isEqualByComparingTo(f.total());
    }

    @Test
    void driverEarningsByPlan() {
        PricingCalculator c = calculator("1.0");
        // fare 12.75, booking fee 2.00 (airport fees are never earnings)
        assertThat(c.driverEarnings(usd("12.75"), usd("2.00"), DriverPlan.COMMISSION))
                .isEqualByComparingTo("10.71");   // fare − 16%; the platform keeps the booking fee
        assertThat(c.driverEarnings(usd("12.75"), usd("2.00"), DriverPlan.PRO))
                .isEqualByComparingTo("14.75");   // fare + booking fee
    }

    @Test
    void eachAirportChargesItsOwnPickupAndDropoffFee() {
        PricingCalculator c = calculator("1.0");
        assertThat(c.airportFee(null, null)).isEqualByComparingTo("0.00");     // not at an airport
        assertThat(c.airportFee(XNA, null)).isEqualByComparingTo("2.00");      // pickup at XNA
        assertThat(c.airportFee(null, XNA)).isEqualByComparingTo("3.00");      // drop-off at XNA
        assertThat(c.airportFee(XNA, XNA)).isEqualByComparingTo("5.00");
        assertThat(c.airportFee(FREE, FREE)).isEqualByComparingTo("0.00");     // an airport that charges nothing
    }

    @Test
    void cancellationFeeAndWhoGetsIt() {
        PricingCalculator c = calculator("1.0");
        assertThat(c.cancellationFee()).isEqualByComparingTo("5.00");
        assertThat(c.cancellationEarnings(usd("5.00"), DriverPlan.PRO)).isEqualByComparingTo("5.00");
        assertThat(c.cancellationEarnings(usd("5.00"), DriverPlan.COMMISSION)).isEqualByComparingTo("4.20");  // − 0.80
    }

    @Test
    void longPickupFee() {
        PricingCalculator c = calculator("1.0");
        assertThat(c.longPickupFee(usd("8"))).isEqualByComparingTo("0.00");     // within 10 minutes: free
        assertThat(c.longPickupFee(usd("10"))).isEqualByComparingTo("0.00");
        assertThat(c.longPickupFee(usd("16"))).isEqualByComparingTo("1.50");    // 6 extra minutes × 0.25
    }
}
