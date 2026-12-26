package com.rideapp.trip.controller;

import com.rideapp.trip.constants.ApiPaths;
import com.rideapp.trip.model.PageResponse;
import com.rideapp.trip.model.RideResponse;
import com.rideapp.trip.service.RideService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Driver app lists: rides waiting for a driver, and the driver's own history. */
@RestController
@RequestMapping(ApiPaths.DRIVER)
@RequiredArgsConstructor
public class DriverRideController {

    private final RideService rideService;

    @Operation(summary = "Rides waiting for a driver",
            description = "Approved drivers only. Oldest first; paged (page from 0, size default 20). "
                    + "Later limited to nearby rides by the geo service.")
    @GetMapping(ApiPaths.DRIVER_RIDE_REQUESTS)
    public PageResponse<RideResponse> rideRequests(@RequestHeader(ApiPaths.USER_ID_HEADER) UUID userId,
                                                   @RequestParam(value = "page", required = false) Integer page,
                                                   @RequestParam(value = "size", required = false) Integer size) {
        return rideService.rideRequests(userId, page, size);
    }

    @Operation(summary = "The driver's ride history", description = "Newest first, with earnings per ride. Paged.")
    @GetMapping(ApiPaths.DRIVER_RIDES)
    public PageResponse<RideResponse> history(@RequestHeader(ApiPaths.USER_ID_HEADER) UUID userId,
                                              @RequestParam(value = "page", required = false) Integer page,
                                              @RequestParam(value = "size", required = false) Integer size) {
        return rideService.driverHistory(userId, page, size);
    }
}
