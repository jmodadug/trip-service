package com.rideapp.trip.controller;

import com.rideapp.trip.constants.ApiPaths;
import com.rideapp.trip.model.QuoteRequest;
import com.rideapp.trip.model.QuoteResponse;
import com.rideapp.trip.service.QuoteService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Prices before booking. Riders can see prices without logging in. */
@RestController
@RequestMapping(ApiPaths.QUOTES)
@RequiredArgsConstructor
public class QuoteController {

    private final QuoteService quoteService;

    @Operation(summary = "Get an upfront price",
            description = "Pickup, drop-off and ride type in; distance, time, the full fare breakdown and how long "
                    + "the price holds out. X-User-Id is optional: riders can browse prices before logging in.")
    @PostMapping
    public QuoteResponse quote(@RequestHeader(value = ApiPaths.USER_ID_HEADER, required = false) UUID userId,
                               @Valid @RequestBody QuoteRequest request) {
        return quoteService.quote(userId, request);
    }

    @Operation(summary = "Get a quote again by id")
    @GetMapping(ApiPaths.QUOTE_BY_ID)
    public QuoteResponse get(@PathVariable("quoteId") UUID quoteId) {
        return quoteService.get(quoteId);
    }
}
