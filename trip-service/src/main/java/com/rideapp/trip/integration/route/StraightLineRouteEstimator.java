package com.rideapp.trip.integration.route;

import com.rideapp.trip.config.RouteEstimateProperties;
import com.rideapp.trip.exception.ApiException;
import com.rideapp.trip.model.Location;
import com.rideapp.trip.util.GeoMath;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * TEMPORARY until the geo service exists: straight-line distance × road factor, and time from an average
 * city speed (app.route-estimate). Good enough to test prices; real routes come from Google Routes.
 */
@Component
@RequiredArgsConstructor
public class StraightLineRouteEstimator implements RouteEstimator {

    private final RouteEstimateProperties properties;

    @Override
    public RouteEstimate estimate(Location from, Location to) {
        double straight = GeoMath.haversineMiles(from.lat(), from.lng(), to.lat(), to.lng());
        double miles = straight * properties.roadFactor();
        if (miles < properties.minimumMiles()) {
            throw ApiException.badRequest("Pickup and drop-off are too close together");
        }
        double minutes = Math.max(1.0, miles / properties.averageSpeedMph() * 60.0);
        return new RouteEstimate(BigDecimal.valueOf(miles).setScale(2, RoundingMode.HALF_UP),
                BigDecimal.valueOf(minutes).setScale(1, RoundingMode.HALF_UP));
    }
}
