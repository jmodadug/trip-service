package com.rideapp.trip.controller;

import com.rideapp.trip.constants.ApiPaths;
import com.rideapp.trip.model.BookRideRequest;
import com.rideapp.trip.model.CancelRideRequest;
import com.rideapp.trip.model.PageResponse;
import com.rideapp.trip.model.RatingRequest;
import com.rideapp.trip.model.RatingResponse;
import com.rideapp.trip.model.RideResponse;
import com.rideapp.trip.model.StartRideRequest;
import com.rideapp.trip.service.RatingService;
import com.rideapp.trip.service.RideService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Rides: the rider books and cancels; the driver accepts, arrives, starts and completes; both rate. */
@RestController
@RequestMapping(ApiPaths.RIDES)
@RequiredArgsConstructor
public class RideController {

    private final RideService rideService;
    private final RatingService ratingService;

    @Operation(summary = "Book a ride at a quoted price",
            description = "The rider must have finished sign-up and have no other ride in progress. "
                    + "The ride waits for a driver (REQUESTED). The response has the PIN to show the driver.")
    @PostMapping
    public RideResponse book(@RequestHeader(ApiPaths.USER_ID_HEADER) UUID userId,
                             @Valid @RequestBody BookRideRequest request) {
        return rideService.book(userId, request.quoteId());
    }

    @Operation(summary = "The rider's ride history", description = "Newest first. Paged: page from 0, size default 20.")
    @GetMapping
    public PageResponse<RideResponse> history(@RequestHeader(ApiPaths.USER_ID_HEADER) UUID userId,
                                              @RequestParam(value = "page", required = false) Integer page,
                                              @RequestParam(value = "size", required = false) Integer size) {
        return rideService.riderHistory(userId, page, size);
    }

    @Operation(summary = "The user's ride in progress", description = "As rider or as driver; 404 when there is none.")
    @GetMapping(ApiPaths.RIDE_CURRENT)
    public RideResponse current(@RequestHeader(ApiPaths.USER_ID_HEADER) UUID userId) {
        return rideService.current(userId);
    }

    @Operation(summary = "One ride", description = "Only its rider or driver can see it.")
    @GetMapping(ApiPaths.RIDE_BY_ID)
    public RideResponse get(@RequestHeader(ApiPaths.USER_ID_HEADER) UUID userId,
                            @PathVariable("rideId") UUID rideId) {
        return rideService.get(userId, rideId);
    }

    @Operation(summary = "Cancel a ride",
            description = "Rider: cancels until the trip starts. Driver: drops the ride before the trip starts, "
                    + "and it goes back to waiting for another driver.")
    @PostMapping(ApiPaths.RIDE_CANCEL)
    public RideResponse cancel(@RequestHeader(ApiPaths.USER_ID_HEADER) UUID userId,
                               @PathVariable("rideId") UUID rideId,
                               @Valid @RequestBody(required = false) CancelRideRequest request) {
        return rideService.cancel(userId, rideId, request == null ? null : request.reason());
    }

    @Operation(summary = "Driver accepts a ride", description = "Approved drivers with no other ride in progress. "
            + "If two drivers accept at once, the second gets 409.")
    @PostMapping(ApiPaths.RIDE_ACCEPT)
    public RideResponse accept(@RequestHeader(ApiPaths.USER_ID_HEADER) UUID userId,
                               @PathVariable("rideId") UUID rideId) {
        return rideService.accept(userId, rideId);
    }

    @Operation(summary = "Driver has arrived at the pickup")
    @PostMapping(ApiPaths.RIDE_ARRIVED)
    public RideResponse arrived(@RequestHeader(ApiPaths.USER_ID_HEADER) UUID userId,
                                @PathVariable("rideId") UUID rideId) {
        return rideService.arrived(userId, rideId);
    }

    @Operation(summary = "Driver starts the trip", description = "Needs the PIN the rider shows the driver.")
    @PostMapping(ApiPaths.RIDE_START)
    public RideResponse start(@RequestHeader(ApiPaths.USER_ID_HEADER) UUID userId,
                              @PathVariable("rideId") UUID rideId,
                              @Valid @RequestBody StartRideRequest request) {
        return rideService.start(userId, rideId, request.pin());
    }

    @Operation(summary = "Driver completes the trip",
            description = "Charges the quoted total and records the driver's earnings for their plan.")
    @PostMapping(ApiPaths.RIDE_COMPLETE)
    public RideResponse complete(@RequestHeader(ApiPaths.USER_ID_HEADER) UUID userId,
                                 @PathVariable("rideId") UUID rideId) {
        return rideService.complete(userId, rideId);
    }

    @Operation(summary = "Rate a completed ride",
            description = "The rider rates the driver and the driver rates the rider, once each, 1 to 5 stars.")
    @PostMapping(ApiPaths.RIDE_RATINGS)
    public RatingResponse rate(@RequestHeader(ApiPaths.USER_ID_HEADER) UUID userId,
                               @PathVariable("rideId") UUID rideId,
                               @Valid @RequestBody RatingRequest request) {
        return ratingService.rate(userId, rideId, request);
    }
}
