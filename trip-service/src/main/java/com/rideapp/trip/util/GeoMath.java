package com.rideapp.trip.util;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Distance on the Earth's surface. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)   // static helpers only
public final class GeoMath {

    private static final double EARTH_RADIUS_MILES = 3958.8;

    /** Straight-line ("as the crow flies") distance in miles between two points. */
    public static double haversineMiles(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_MILES * Math.asin(Math.sqrt(a));
    }
}
