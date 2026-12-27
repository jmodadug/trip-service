package com.rideapp.trip.service;

import com.rideapp.trip.config.PricingProperties;
import com.rideapp.trip.config.RideProperties;
import com.rideapp.trip.entity.Quote;
import com.rideapp.trip.exception.ApiException;
import com.rideapp.trip.integration.route.RouteEstimate;
import com.rideapp.trip.integration.route.RouteEstimator;
import com.rideapp.trip.mapper.ResponseMapper;
import com.rideapp.trip.model.FareBreakdown;
import com.rideapp.trip.model.Location;
import com.rideapp.trip.model.QuoteRequest;
import com.rideapp.trip.model.QuoteResponse;
import com.rideapp.trip.repository.QuoteRepository;
import com.rideapp.trip.util.GeoMath;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Upfront prices: route estimate + fare formula, saved so booking charges exactly what was shown. */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuoteService {

    private final RouteEstimator routeEstimator;
    private final PricingCalculator pricingCalculator;
    private final PricingProperties pricingProperties;
    private final RideProperties rideProperties;
    private final QuoteRepository quoteRepository;
    private final Clock clock;

    /** riderId is null when the rider is just browsing prices before logging in. */
    public QuoteResponse quote(UUID riderId, QuoteRequest request) {
        RouteEstimate route = routeEstimator.estimate(request.pickup(), request.dropoff());
        if (route.miles().compareTo(rideProperties.maxTripMiles()) > 0) {
            throw ApiException.badRequest("This trip is too long. Rides can be up to "
                    + rideProperties.maxTripMiles().stripTrailingZeros().toPlainString() + " miles");
        }
        BigDecimal airportFee = pricingCalculator.airportFee(airportAt(request.pickup()), airportAt(request.dropoff()));
        FareBreakdown fare = pricingCalculator.fare(request.rideType(), route.miles(), route.minutes(), airportFee);
        Instant now = Instant.now(clock);

        Quote quote = quoteRepository.save(Quote.builder()
                .riderId(riderId)
                .rideType(request.rideType())
                .pickupLat(request.pickup().lat())
                .pickupLng(request.pickup().lng())
                .pickupAddress(request.pickup().address())
                .dropoffLat(request.dropoff().lat())
                .dropoffLng(request.dropoff().lng())
                .dropoffAddress(request.dropoff().address())
                .distanceMiles(route.miles())
                .durationMinutes(route.minutes())
                .baseFare(fare.baseFare())
                .distanceFare(fare.distanceFare())
                .timeFare(fare.timeFare())
                .rideTypeAdjustment(fare.rideTypeAdjustment())
                .surgeMultiplier(fare.surgeMultiplier())
                .surgeAmount(fare.surgeAmount())
                .minimumFareAdjustment(fare.minimumFareAdjustment())
                .bookingFee(fare.bookingFee())
                .airportFee(fare.airportFee())
                .total(fare.total())
                .currency(fare.currency())
                .createdAt(now)
                .expiresAt(now.plus(pricingProperties.quoteTtl()))
                .build());
        log.info("Quote {} created ({}, {} miles)", quote.getId(), quote.getRideType(), quote.getDistanceMiles());
        return ResponseMapper.toQuoteResponse(quote);
    }

    public QuoteResponse get(UUID quoteId) {
        return ResponseMapper.toQuoteResponse(
                quoteRepository.findById(quoteId).orElseThrow(() -> ApiException.notFound("Quote")));
    }

    /** The airport this location is at, or null. */
    private PricingProperties.Airport airportAt(Location location) {
        return pricingProperties.airports().stream()
                .filter(a -> GeoMath.haversineMiles(location.lat(), location.lng(), a.lat(), a.lng()) <= a.radiusMiles())
                .findFirst()
                .orElse(null);
    }
}
