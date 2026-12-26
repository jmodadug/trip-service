package com.rideapp.trip.mapper;

import com.rideapp.trip.entity.Quote;
import com.rideapp.trip.entity.Rating;
import com.rideapp.trip.entity.Ride;
import com.rideapp.trip.enums.ActorRole;
import com.rideapp.trip.model.FareBreakdown;
import com.rideapp.trip.model.Location;
import com.rideapp.trip.model.QuoteResponse;
import com.rideapp.trip.model.RatingResponse;
import com.rideapp.trip.model.RideResponse;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Entity → response conversion. Services never return entities. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)   // static helpers only
public final class ResponseMapper {

    public static QuoteResponse toQuoteResponse(Quote quote) {
        return new QuoteResponse(quote.getId(), quote.getRideType().name(), quote.getDistanceMiles(),
                quote.getDurationMinutes(), toFare(quote), quote.getExpiresAt());
    }

    public static FareBreakdown toFare(Quote q) {
        return new FareBreakdown(q.getBaseFare(), q.getDistanceFare(), q.getTimeFare(), q.getRideTypeAdjustment(),
                q.getSurgeMultiplier(), q.getSurgeAmount(), q.getMinimumFareAdjustment(), q.getBookingFee(),
                q.getAirportFee(), q.getTotal(), q.getCurrency());
    }

    /** The rider sees the PIN while the ride is active; only the driver sees earnings and the platform fee. */
    public static RideResponse toRideResponse(Ride ride, Quote quote, ActorRole viewer) {
        boolean rider = viewer == ActorRole.RIDER;
        return new RideResponse(ride.getId(), ride.getStatus().name(), ride.getRideType().name(),
                new Location(quote.getPickupLat(), quote.getPickupLng(), quote.getPickupAddress()),
                new Location(quote.getDropoffLat(), quote.getDropoffLng(), quote.getDropoffAddress()),
                quote.getDistanceMiles(), quote.getDurationMinutes(), toFare(quote),
                ride.getRiderId(), ride.getDriverId(),
                rider && ride.isActive() ? ride.getPinCode() : null,
                rider ? null : ride.getDriverEarnings(),
                rider ? null : ride.getPlatformFee(),
                ride.getCancellationFee(),
                ride.getCancelledBy() == null ? null : ride.getCancelledBy().name(), ride.getCancelReason(),
                ride.getRequestedAt(), ride.getAcceptedAt(), ride.getArrivedAt(), ride.getStartedAt(),
                ride.getCompletedAt(), ride.getCancelledAt());
    }

    public static RatingResponse toRatingResponse(Rating rating) {
        return new RatingResponse(rating.getId(), rating.getRideId(), rating.getRaterRole().name(), rating.getStars(),
                rating.getComment(), rating.getCreatedAt());
    }
}
