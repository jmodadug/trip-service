package com.rideapp.trip.repository;

import com.rideapp.trip.entity.Ride;
import com.rideapp.trip.enums.RideStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface RideRepository extends JpaRepository<Ride, UUID> {

    boolean existsByQuoteId(UUID quoteId);

    boolean existsByRiderIdAndStatusIn(UUID riderId, Collection<RideStatus> statuses);

    boolean existsByDriverIdAndStatusIn(UUID driverId, Collection<RideStatus> statuses);

    Optional<Ride> findFirstByRiderIdAndStatusIn(UUID riderId, Collection<RideStatus> statuses);

    Optional<Ride> findFirstByDriverIdAndStatusIn(UUID driverId, Collection<RideStatus> statuses);

    /** Rider's or driver's history; the Pageable sorts it (newest first). */
    Page<Ride> findByRiderId(UUID riderId, Pageable pageable);

    Page<Ride> findByDriverId(UUID driverId, Pageable pageable);

    /** Rides waiting for a driver. */
    Page<Ride> findByStatus(RideStatus status, Pageable pageable);
}
