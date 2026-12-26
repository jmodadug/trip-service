package com.rideapp.trip.service;

import com.rideapp.trip.entity.Rating;
import com.rideapp.trip.entity.Ride;
import com.rideapp.trip.enums.ActorRole;
import com.rideapp.trip.enums.RideStatus;
import com.rideapp.trip.exception.ApiException;
import com.rideapp.trip.mapper.ResponseMapper;
import com.rideapp.trip.model.RatingRequest;
import com.rideapp.trip.model.RatingResponse;
import com.rideapp.trip.repository.RatingRepository;
import com.rideapp.trip.repository.RideRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** After a completed ride, the rider rates the driver and the driver rates the rider, once each. */
@Slf4j
@Service
@RequiredArgsConstructor
public class RatingService {

    private final RideRepository rideRepository;
    private final RatingRepository ratingRepository;
    private final Clock clock;

    public RatingResponse rate(UUID userId, UUID rideId, RatingRequest request) {
        Ride ride = rideRepository.findById(rideId).orElseThrow(() -> ApiException.notFound("Ride"));
        ActorRole role;
        UUID ratee;
        if (ride.getRiderId().equals(userId)) {
            role = ActorRole.RIDER;
            ratee = ride.getDriverId();
        } else if (userId.equals(ride.getDriverId())) {
            role = ActorRole.DRIVER;
            ratee = ride.getRiderId();
        } else {
            throw ApiException.notFound("Ride");
        }
        if (ride.getStatus() != RideStatus.COMPLETED) {
            throw ApiException.conflict("You can rate a ride once it is completed");
        }
        if (ratingRepository.existsByRideIdAndRaterRole(rideId, role)) {
            throw ApiException.conflict("You already rated this ride");
        }
        Rating rating = ratingRepository.save(Rating.builder()
                .rideId(rideId)
                .raterId(userId)
                .rateeId(ratee)
                .raterRole(role)
                .stars(request.stars().shortValue())
                .comment(request.comment() == null || request.comment().isBlank() ? null : request.comment().trim())
                .createdAt(Instant.now(clock))
                .build());
        log.info("{} {} rated ride {} ({} stars)", role, userId, rideId, request.stars());
        return ResponseMapper.toRatingResponse(rating);
    }
}
