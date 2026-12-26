package com.rideapp.trip.constants;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * URL paths used by the controllers. One path per resource (a noun); the HTTP method says what happens:
 * GET reads, POST creates, PUT replaces, PATCH changes some fields, DELETE removes.
 * Ride actions (accept, arrived, start, complete, cancel) are POSTs on the ride.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)   // static helpers only
public final class ApiPaths {

    public static final String API_V1 = "/v1";

    /** TEMPORARY until auth is integrated: the signed-in user's id, sent by the app. */
    public static final String USER_ID_HEADER = "X-User-Id";

    /** Ties log lines of one request together; sent back on every response. */
    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    public static final String QUOTES = API_V1 + "/quotes";
    public static final String QUOTE_BY_ID = "/{quoteId}";

    public static final String RIDES = API_V1 + "/rides";
    public static final String RIDE_BY_ID = "/{rideId}";
    public static final String RIDE_CURRENT = "/current";
    public static final String RIDE_CANCEL = "/{rideId}/cancel";
    public static final String RIDE_ACCEPT = "/{rideId}/accept";
    public static final String RIDE_ARRIVED = "/{rideId}/arrived";
    public static final String RIDE_START = "/{rideId}/start";
    public static final String RIDE_COMPLETE = "/{rideId}/complete";
    public static final String RIDE_RATINGS = "/{rideId}/ratings";

    /** Driver app lists. */
    public static final String DRIVER = API_V1 + "/driver";
    public static final String DRIVER_RIDE_REQUESTS = "/ride-requests";
    public static final String DRIVER_RIDES = "/rides";
}
