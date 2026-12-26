package com.rideapp.trip.entity;

import com.rideapp.trip.enums.ActorRole;
import com.rideapp.trip.enums.DriverPlan;
import com.rideapp.trip.enums.RideStatus;
import com.rideapp.trip.enums.RideType;
import com.rideapp.trip.exception.ApiException;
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
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * One trip from booking to completion or cancellation. Status changes only through the methods below,
 * each of which checks the ride is in the right state. Two drivers accepting at once: the second save
 * fails on the version number (409).
 */
@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)   // JPA needs an empty constructor; the app uses builder()
@AllArgsConstructor(access = AccessLevel.PRIVATE)    // used only by the builder
@Table(name = "rides")
public class Ride {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Optimistic locking: saving a stale copy of this row fails with 409 instead of overwriting. */
    @Version
    private Long version;

    @Column(name = "quote_id", nullable = false, updatable = false)
    private UUID quoteId;

    @Column(name = "rider_id", nullable = false, updatable = false)
    private UUID riderId;

    @Column(name = "driver_id")
    private UUID driverId;

    @Enumerated(EnumType.STRING)
    @Column(name = "ride_type", nullable = false, length = 20, updatable = false)
    private RideType rideType;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RideStatus status = RideStatus.REQUESTED;

    @Column(name = "pin_code", nullable = false, length = 10, updatable = false)
    private String pinCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "driver_plan", length = 20)
    private DriverPlan driverPlan;

    @Column(name = "driver_earnings")
    private BigDecimal driverEarnings;

    @Column(name = "platform_fee")
    private BigDecimal platformFee;

    @Column(name = "cancellation_fee")
    private BigDecimal cancellationFee;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancelled_by", length = 10)
    private ActorRole cancelledBy;

    @Column(name = "cancel_reason", length = 300)
    private String cancelReason;

    @Builder.Default
    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt = Instant.now();

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "arrived_at")
    private Instant arrivedAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    public boolean isActive() {
        return RideStatus.ACTIVE.contains(status);
    }

    public void accept(UUID driver, DriverPlan plan, Instant now) {
        requireStatus(RideStatus.REQUESTED, "This ride was already taken or cancelled");
        driverId = driver;
        driverPlan = plan;
        status = RideStatus.ACCEPTED;
        acceptedAt = now;
    }

    public void arrive(Instant now) {
        requireStatus(RideStatus.ACCEPTED, "You can only arrive at a ride you accepted");
        status = RideStatus.DRIVER_ARRIVED;
        arrivedAt = now;
    }

    public void start(String pin, Instant now) {
        requireStatus(RideStatus.DRIVER_ARRIVED, "Tap 'I've arrived' before starting the trip");
        if (!pinCode.equals(pin == null ? null : pin.trim())) {
            throw ApiException.badRequest("Wrong PIN. Ask the rider for the PIN shown in their app");
        }
        status = RideStatus.IN_PROGRESS;
        startedAt = now;
    }

    /** Ends the trip and records what the driver earns and what the platform keeps. */
    public void complete(BigDecimal earnings, BigDecimal fee, Instant now) {
        requireStatus(RideStatus.IN_PROGRESS, "Only a trip in progress can be completed");
        driverEarnings = earnings;
        platformFee = fee;
        status = RideStatus.COMPLETED;
        completedAt = now;
    }

    /**
     * True if a rider cancelling now pays the cancellation fee: a driver accepted more than freeWindow ago
     * and the trip hasn't started.
     */
    public boolean isLateCancel(Duration freeWindow, Instant now) {
        return (status == RideStatus.ACCEPTED || status == RideStatus.DRIVER_ARRIVED)
                && acceptedAt != null && now.isAfter(acceptedAt.plus(freeWindow));
    }

    /**
     * The rider cancels: the ride ends. Not possible once the trip has started. fee is the cancellation fee
     * (null when cancelling is free) and driverShare what the driver earns from it.
     */
    public void cancelByRider(String reason, Instant now, BigDecimal fee, BigDecimal driverShare) {
        if (status != RideStatus.REQUESTED && status != RideStatus.ACCEPTED && status != RideStatus.DRIVER_ARRIVED) {
            throw ApiException.conflict("This ride can no longer be cancelled");
        }
        if (fee != null) {
            cancellationFee = fee;
            driverEarnings = driverShare;
            platformFee = fee.subtract(driverShare);
        }
        status = RideStatus.CANCELLED;
        cancelledBy = ActorRole.RIDER;
        cancelReason = reason;
        cancelledAt = now;
    }

    /** The driver drops the ride before the trip starts: it goes back to waiting for another driver. */
    public void releaseByDriver() {
        if (status != RideStatus.ACCEPTED && status != RideStatus.DRIVER_ARRIVED) {
            throw ApiException.conflict("This ride can no longer be cancelled by the driver");
        }
        driverId = null;
        driverPlan = null;
        acceptedAt = null;
        arrivedAt = null;
        status = RideStatus.REQUESTED;
    }

    private void requireStatus(RideStatus expected, String message) {
        if (status != expected) {
            throw ApiException.conflict(message);
        }
    }
}
