package com.rideapp.trip.repository;

import com.rideapp.trip.entity.RideEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RideEventRepository extends JpaRepository<RideEvent, UUID> {

    List<RideEvent> findByRideIdOrderByCreatedAtAsc(UUID rideId);
}
