package com.rideapp.trip.integration.account;

import com.rideapp.trip.config.ServicesProperties;
import com.rideapp.trip.constants.ApiPaths;
import com.rideapp.trip.exception.ApiException;
import com.rideapp.trip.integration.http.ServiceClientFactory;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.UUID;

/** Asks account-service who a rider or driver is (status, profile, driver plan and approval). */
@Component
@RequiredArgsConstructor
public class AccountClient {

    private final ServiceClientFactory serviceClientFactory;
    private final ServicesProperties servicesProperties;
    private RestClient client;

    @PostConstruct
    void init() {
        client = serviceClientFactory.create(servicesProperties.accountServiceUrl());
    }

    /** The user, or 404 if account-service doesn't know them. */
    public AccountUser getUser(UUID userId) {
        return client.get()
                .uri("/v1/profile")
                .header(ApiPaths.USER_ID_HEADER, userId.toString())
                .retrieve()
                .onStatus(status -> status.value() == HttpStatus.NOT_FOUND.value(), (request, response) -> {
                    throw ApiException.notFound("User");
                })
                .body(AccountUser.class);
    }
}
