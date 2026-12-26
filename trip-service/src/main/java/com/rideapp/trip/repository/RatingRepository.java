package com.rideapp.trip.repository;

import com.rideapp.trip.entity.Rating;
import com.rideapp.trip.enums.ActorRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RatingRepository extends JpaRepository<Rating, UUID> {

    boolean existsByRideIdAndRaterRole(UUID rideId, ActorRole raterRole);
}
