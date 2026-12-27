package com.rideapp.trip.controller;

import com.jayway.jsonpath.JsonPath;
import com.rideapp.trip.config.RequestLoggingFilter;
import com.rideapp.trip.integration.account.AccountClient;
import com.rideapp.trip.integration.account.AccountUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The whole trip flow through the API, against a real Postgres. account-service is replaced by a mock. */
@SpringBootTest
class TripFlowTest {

    private static final String USER_ID = "X-User-Id";
    // Fayetteville, AR: Dickson Street → University of Arkansas; and XNA airport
    private static final String TOWN_TRIP = "{\"pickup\":{\"lat\":36.0663,\"lng\":-94.1574,\"address\":\"Dickson St\"},"
            + "\"dropoff\":{\"lat\":36.0687,\"lng\":-94.1748,\"address\":\"Old Main\"},\"rideType\":\"STANDARD\"}";
    private static final String AIRPORT_TRIP = "{\"pickup\":{\"lat\":36.0663,\"lng\":-94.1574},"
            + "\"dropoff\":{\"lat\":36.2819,\"lng\":-94.3068},\"rideType\":\"SUV\"}";

    @Autowired
    WebApplicationContext context;

    @MockitoBean
    AccountClient accountClient;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean(RequestLoggingFilter.class))
                .build();
    }

    @Test
    void fullRideFromQuoteToRatings() throws Exception {
        String rider = rider(true);
        String driver = driver("COMMISSION", "APPROVED");
        String otherDriver = driver("PRO", "APPROVED");

        // Price without logging in
        String quoteId = quote(null, TOWN_TRIP);
        mvc.perform(get("/v1/quotes/" + quoteId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fare.currency").value("USD"))
                .andExpect(jsonPath("$.fare.bookingFee").value(2.0))
                .andExpect(jsonPath("$.fare.airportFee").value(0.0));

        // Book it
        MvcResult booked = mvc.perform(post("/v1/rides").header(USER_ID, rider)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quoteId\":\"" + quoteId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.pin").isString())
                .andReturn();
        String rideId = JsonPath.read(booked.getResponse().getContentAsString(), "$.id");
        String pin = JsonPath.read(booked.getResponse().getContentAsString(), "$.pin");
        assertThat(pin).hasSize(4);

        // Same quote again, or a second ride: refused
        mvc.perform(post("/v1/rides").header(USER_ID, rider)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quoteId\":\"" + quoteId + "\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/v1/rides").header(USER_ID, rider).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quoteId\":\"" + quote(rider, TOWN_TRIP) + "\"}"))
                .andExpect(status().isConflict());

        // Strangers can't see it; drivers see waiting rides
        mvc.perform(get("/v1/rides/" + rideId).header(USER_ID, UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/v1/driver/ride-requests?size=5").header(USER_ID, driver))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").isNumber());

        // Accept: the driver sees no PIN; a second driver is too late
        mvc.perform(post("/v1/rides/" + rideId + "/accept").header(USER_ID, driver))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.driverId").value(driver))
                .andExpect(jsonPath("$.pin").doesNotExist());
        mvc.perform(post("/v1/rides/" + rideId + "/accept").header(USER_ID, otherDriver))
                .andExpect(status().isConflict());
        mvc.perform(get("/v1/rides/current").header(USER_ID, rider))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(rideId))
                .andExpect(jsonPath("$.pin").value(pin));

        // Start needs "arrived" first, then the right PIN
        mvc.perform(post("/v1/rides/" + rideId + "/start").header(USER_ID, driver)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pin\":\"" + pin + "\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/v1/rides/" + rideId + "/arrived").header(USER_ID, driver))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRIVER_ARRIVED"));
        mvc.perform(post("/v1/rides/" + rideId + "/start").header(USER_ID, driver)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pin\":\"" + wrong(pin) + "\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/v1/rides/" + rideId + "/start").header(USER_ID, driver)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pin\":\"" + pin + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // Too late for the rider to cancel
        mvc.perform(post("/v1/rides/" + rideId + "/cancel").header(USER_ID, rider)).andExpect(status().isConflict());

        // Complete: commission driver earns the fare minus 16%; the platform keeps the rest
        MvcResult done = mvc.perform(post("/v1/rides/" + rideId + "/complete").header(USER_ID, driver))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn();
        String json = done.getResponse().getContentAsString();
        BigDecimal total = new BigDecimal(JsonPath.read(json, "$.fare.total").toString());
        BigDecimal fees = new BigDecimal(JsonPath.read(json, "$.fare.bookingFee").toString())
                .add(new BigDecimal(JsonPath.read(json, "$.fare.airportFee").toString()));
        BigDecimal fare = total.subtract(fees);
        BigDecimal commission = fare.multiply(new BigDecimal("0.16")).setScale(2, java.math.RoundingMode.HALF_UP);
        BigDecimal earnings = new BigDecimal(JsonPath.read(json, "$.driverEarnings").toString());
        BigDecimal platformFee = new BigDecimal(JsonPath.read(json, "$.platformFee").toString());
        assertThat(earnings).isEqualByComparingTo(fare.subtract(commission));
        BigDecimal airportFee = new BigDecimal(JsonPath.read(json, "$.fare.airportFee").toString());
        assertThat(earnings.add(platformFee).add(airportFee)).isEqualByComparingTo(total);

        // The rider never sees driver earnings, and the PIN is gone after the ride
        mvc.perform(get("/v1/rides/" + rideId).header(USER_ID, rider))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.driverEarnings").doesNotExist())
                .andExpect(jsonPath("$.pin").doesNotExist());

        // Ratings: once each side, 1-5 stars, only the people on the ride
        mvc.perform(post("/v1/rides/" + rideId + "/ratings").header(USER_ID, rider)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stars\":6}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/v1/rides/" + rideId + "/ratings").header(USER_ID, rider)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stars\":5,\"comment\":\"Great\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.raterRole").value("RIDER"));
        mvc.perform(post("/v1/rides/" + rideId + "/ratings").header(USER_ID, rider)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stars\":4}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/v1/rides/" + rideId + "/ratings").header(USER_ID, driver)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stars\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.raterRole").value("DRIVER"));
        mvc.perform(post("/v1/rides/" + rideId + "/ratings").header(USER_ID, otherDriver)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stars\":1}"))
                .andExpect(status().isNotFound());

        // History on both sides
        mvc.perform(get("/v1/rides").header(USER_ID, rider))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(rideId));
        mvc.perform(get("/v1/driver/rides").header(USER_ID, driver))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(rideId))
                .andExpect(jsonPath("$.content[0].driverEarnings").isNumber());
    }

    @Test
    void proDriverKeepsTheWholeFareAndAirportFeeApplies() throws Exception {
        String rider = rider(true);
        String driver = driver("PRO", "APPROVED");
        String rideId = book(rider, quote(rider, AIRPORT_TRIP));
        String pin = JsonPath.read(mvc.perform(get("/v1/rides/" + rideId).header(USER_ID, rider))
                .andReturn().getResponse().getContentAsString(), "$.pin");

        mvc.perform(post("/v1/rides/" + rideId + "/accept").header(USER_ID, driver)).andExpect(status().isOk());
        mvc.perform(post("/v1/rides/" + rideId + "/arrived").header(USER_ID, driver)).andExpect(status().isOk());
        mvc.perform(post("/v1/rides/" + rideId + "/start").header(USER_ID, driver)
                .contentType(MediaType.APPLICATION_JSON).content("{\"pin\":\"" + pin + "\"}")).andExpect(status().isOk());
        String json = mvc.perform(post("/v1/rides/" + rideId + "/complete").header(USER_ID, driver))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fare.airportFee").value(2.0))
                .andReturn().getResponse().getContentAsString();
        BigDecimal total = new BigDecimal(JsonPath.read(json, "$.fare.total").toString());
        BigDecimal earnings = new BigDecimal(JsonPath.read(json, "$.driverEarnings").toString());
        BigDecimal platformFee = new BigDecimal(JsonPath.read(json, "$.platformFee").toString());
        // PRO: the driver gets everything except the airport fee, which goes to the airport
        assertThat(earnings).isEqualByComparingTo(total.subtract(new BigDecimal("2.00")));
        assertThat(platformFee).isEqualByComparingTo("0.00");
    }

    @Test
    void cancelling() throws Exception {
        String rider = rider(true);
        String driver = driver("COMMISSION", "APPROVED");

        // Driver drops the ride: it waits for another driver
        String rideId = book(rider, quote(rider, TOWN_TRIP));
        mvc.perform(post("/v1/rides/" + rideId + "/accept").header(USER_ID, driver)).andExpect(status().isOk());
        mvc.perform(post("/v1/rides/" + rideId + "/cancel").header(USER_ID, driver))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.driverId").doesNotExist());

        // Rider cancels: the ride ends, with the reason
        mvc.perform(post("/v1/rides/" + rideId + "/cancel").header(USER_ID, rider)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Plans changed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelledBy").value("RIDER"))
                .andExpect(jsonPath("$.cancelReason").value("Plans changed"))
                .andExpect(jsonPath("$.cancellationFee").doesNotExist());   // no driver yet: free
        mvc.perform(get("/v1/rides/current").header(USER_ID, rider)).andExpect(status().isNotFound());
    }

    @Test
    void onlyReadyRidersBookAndOnlyApprovedDriversDrive() throws Exception {
        String newRider = rider(false);
        mvc.perform(post("/v1/rides").header(USER_ID, newRider).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quoteId\":\"" + quote(newRider, TOWN_TRIP) + "\"}"))
                .andExpect(status().isForbidden());

        String pending = driver("COMMISSION", "PENDING");
        mvc.perform(get("/v1/driver/ride-requests").header(USER_ID, pending)).andExpect(status().isForbidden());

        String rider = rider(true);
        String rideId = book(rider, quote(rider, TOWN_TRIP));
        mvc.perform(post("/v1/rides/" + rideId + "/accept").header(USER_ID, pending))
                .andExpect(status().isForbidden());
    }

    @Test
    void badQuotes() throws Exception {
        mvc.perform(post("/v1/quotes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pickup\":{\"lat\":36.0663,\"lng\":-94.1574},"
                                + "\"dropoff\":{\"lat\":36.0663,\"lng\":-94.1574},\"rideType\":\"STANDARD\"}"))
                .andExpect(status().isBadRequest());   // same place
        mvc.perform(post("/v1/quotes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pickup\":{\"lat\":136,\"lng\":-94.1},"
                                + "\"dropoff\":{\"lat\":36.07,\"lng\":-94.17},\"rideType\":\"STANDARD\"}"))
                .andExpect(status().isBadRequest());   // latitude out of range
        mvc.perform(post("/v1/quotes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pickup\":{\"lat\":37.7880,\"lng\":-122.4075},"
                                + "\"dropoff\":{\"lat\":36.0663,\"lng\":-94.1574},\"rideType\":\"STANDARD\"}"))
                .andExpect(status().isBadRequest())   // San Francisco to Fayetteville: over app.rides.max-trip-miles
                .andExpect(jsonPath("$.detail").value("This trip is too long. Rides can be up to 100 miles"));
        mvc.perform(get("/v1/quotes/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void everyResponseCarriesARequestId() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(header().exists("X-Request-Id"));
    }

    // ------------------------------------------------------------------ helpers

    private String rider(boolean profileComplete) {
        UUID id = UUID.randomUUID();
        given(accountClient.getUser(id)).willReturn(new AccountUser(id, "ACTIVE", "RIDER", profileComplete, null));
        return id.toString();
    }

    private String driver(String plan, String approval) {
        UUID id = UUID.randomUUID();
        given(accountClient.getUser(id)).willReturn(
                new AccountUser(id, "ACTIVE", "DRIVER", true, new AccountUser.Driver(plan, approval)));
        return id.toString();
    }

    private String quote(String userId, String body) throws Exception {
        var request = post("/v1/quotes").contentType(MediaType.APPLICATION_JSON).content(body);
        if (userId != null) {
            request.header(USER_ID, userId);
        }
        MvcResult result = mvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fare.total").isNumber())
                .andExpect(jsonPath("$.expiresAt").isString())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private String book(String rider, String quoteId) throws Exception {
        MvcResult result = mvc.perform(post("/v1/rides").header(USER_ID, rider)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quoteId\":\"" + quoteId + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private static String wrong(String pin) {
        return pin.equals("0000") ? "1111" : "0000";
    }

    @Test
    void browsersMayCallOnlyFromListedWebsites() throws Exception {
        // app.cors.allowed-origins lists the rider web app on http://localhost:8090
        mvc.perform(options("/v1/quotes")
                        .header("Origin", "http://localhost:8090")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type,x-user-id,x-request-id"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:8090"));

        mvc.perform(options("/v1/quotes")
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }
}
