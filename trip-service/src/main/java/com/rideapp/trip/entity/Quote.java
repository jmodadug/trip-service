package com.rideapp.trip.entity;

import com.rideapp.trip.enums.RideType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** An upfront price for one trip and ride type. Never changes after it is saved. */
@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)   // JPA needs an empty constructor; the app uses builder()
@AllArgsConstructor(access = AccessLevel.PRIVATE)    // used only by the builder
@Table(name = "quotes")
public class Quote {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Optimistic locking: saving a stale copy of this row fails with 409 instead of overwriting. */
    @Version
    private Long version;

    @Column(name = "rider_id", updatable = false)
    private UUID riderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "ride_type", nullable = false, length = 20, updatable = false)
    private RideType rideType;

    @Column(name = "pickup_lat", nullable = false, updatable = false)
    private double pickupLat;

    @Column(name = "pickup_lng", nullable = false, updatable = false)
    private double pickupLng;

    @Column(name = "pickup_address", length = 300, updatable = false)
    private String pickupAddress;

    @Column(name = "dropoff_lat", nullable = false, updatable = false)
    private double dropoffLat;

    @Column(name = "dropoff_lng", nullable = false, updatable = false)
    private double dropoffLng;

    @Column(name = "dropoff_address", length = 300, updatable = false)
    private String dropoffAddress;

    @Column(name = "distance_miles", nullable = false, updatable = false)
    private BigDecimal distanceMiles;

    @Column(name = "duration_minutes", nullable = false, updatable = false)
    private BigDecimal durationMinutes;

    @Column(name = "base_fare", nullable = false, updatable = false)
    private BigDecimal baseFare;

    @Column(name = "distance_fare", nullable = false, updatable = false)
    private BigDecimal distanceFare;

    @Column(name = "time_fare", nullable = false, updatable = false)
    private BigDecimal timeFare;

    @Column(name = "ride_type_adjustment", nullable = false, updatable = false)
    private BigDecimal rideTypeAdjustment;

    @Column(name = "surge_multiplier", nullable = false, updatable = false)
    private BigDecimal surgeMultiplier;

    @Column(name = "surge_amount", nullable = false, updatable = false)
    private BigDecimal surgeAmount;

    @Column(name = "minimum_fare_adjustment", nullable = false, updatable = false)
    private BigDecimal minimumFareAdjustment;

    @Column(name = "booking_fee", nullable = false, updatable = false)
    private BigDecimal bookingFee;

    @Column(name = "airport_fee", nullable = false, updatable = false)
    private BigDecimal airportFee;

    @Column(nullable = false, updatable = false)
    private BigDecimal total;

    @Column(nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Builder.Default
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    /** The fare without the booking and airport fees: what driver earnings are based on. */
    public BigDecimal fareBeforeFees() {
        return total.subtract(bookingFee).subtract(airportFee);
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }
}
