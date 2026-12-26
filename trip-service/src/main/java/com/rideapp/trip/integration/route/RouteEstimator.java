package com.rideapp.trip.integration.route;

import com.rideapp.trip.model.Location;

/**
 * Distance and time for a trip. StraightLineRouteEstimator estimates it for now; a geo-service
 * (Google Routes) version replaces it without changing the services.
 */
public interface RouteEstimator {

    RouteEstimate estimate(Location from, Location to);
}
