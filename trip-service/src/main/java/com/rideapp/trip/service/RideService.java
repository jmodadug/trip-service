package com.rideapp.trip.service;

import com.rideapp.trip.config.CancellationProperties;
import com.rideapp.trip.config.RideProperties;
import com.rideapp.trip.entity.Quote;
import com.rideapp.trip.entity.Ride;
import com.rideapp.trip.entity.RideEvent;
import com.rideapp.trip.enums.ActorRole;
import com.rideapp.trip.enums.DriverPlan;
import com.rideapp.trip.enums.RideStatus;
import com.rideapp.trip.exception.ApiException;
import com.rideapp.trip.integration.account.AccountClient;
import com.rideapp.trip.integration.account.AccountUser;
import com.rideapp.trip.mapper.ResponseMapper;
import com.rideapp.trip.model.PageResponse;
import com.rideapp.trip.model.RideResponse;
import com.rideapp.trip.repository.QuoteRepository;
import com.rideapp.trip.repository.RideEventRepository;
import com.rideapp.trip.repository.RideRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Booking and the ride's life. Each change saves the ride and a ride event together (TransactionTemplate),
 * and account-service is asked about the rider or driver BEFORE the transaction starts, so no database
 * transaction waits on another service.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RideService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RideRepository rideRepository;
    private final QuoteRepository quoteRepository;
    private final RideEventRepository rideEventRepository;
    private final AccountClient accountClient;
    private final PricingCalculator pricingCalculator;
    private final RideProperties rideProperties;
    private final CancellationProperties cancellation;
    private final Paging paging;
    private final TransactionTemplate tx;
    private final Clock clock;

    // ------------------------------------------------------------------ rider

    public RideResponse book(UUID riderId, UUID quoteId) {
        AccountUser rider = accountClient.getUser(riderId);
        if (!rider.isActive()) {
            throw ApiException.forbidden("This account is not active. Please contact support.");
        }
        if (!rider.profileComplete()) {
            throw ApiException.forbidden("Add your first and last name before booking a ride");
        }
        Ride ride = tx.execute(status -> {
            Quote quote = quoteRepository.findById(quoteId).orElseThrow(() -> ApiException.notFound("Quote"));
            if (quote.getRiderId() != null && !quote.getRiderId().equals(riderId)) {
                throw ApiException.notFound("Quote");
            }
            if (quote.isExpired(Instant.now(clock))) {
                throw ApiException.conflict("This price has expired. Get a new price and book again");
            }
            if (rideRepository.existsByQuoteId(quoteId)) {
                throw ApiException.conflict("This price was already booked");
            }
            if (rideRepository.existsByRiderIdAndStatusIn(riderId, RideStatus.ACTIVE)) {
                throw ApiException.conflict("You already have a ride in progress");
            }
            Ride saved = rideRepository.save(Ride.builder()
                    .quoteId(quoteId)
                    .riderId(riderId)
                    .rideType(quote.getRideType())
                    .pinCode(newPin())
                    .requestedAt(Instant.now(clock))
                    .build());
            event(saved, riderId, ActorRole.RIDER);
            return saved;
        });
        log.info("Rider {} booked ride {}", riderId, ride.getId());
        return view(ride, ActorRole.RIDER);
    }

    /** The rider cancels (ride ends), or the driver drops it (ride waits for another driver). */
    public RideResponse cancel(UUID userId, UUID rideId, String reason) {
        Ride ride = tx.execute(status -> {
            Ride r = find(rideId);
            if (r.getRiderId().equals(userId)) {
                Instant now = Instant.now(clock);
                BigDecimal fee = null;
                BigDecimal driverShare = null;
                if (r.isLateCancel(cancellation.freeWindow(), now)) {
                    fee = pricingCalculator.cancellationFee();
                    driverShare = pricingCalculator.cancellationEarnings(fee, r.getDriverPlan());
                }
                r.cancelByRider(reason == null ? null : reason.trim(), now, fee, driverShare);
                event(r, userId, ActorRole.RIDER);
            } else if (userId.equals(r.getDriverId())) {
                r.releaseByDriver();
                event(r, userId, ActorRole.DRIVER);
            } else {
                throw ApiException.notFound("Ride");
            }
            return rideRepository.save(r);
        });
        ActorRole role = ride.getRiderId().equals(userId) ? ActorRole.RIDER : ActorRole.DRIVER;
        log.info("{} {} cancelled ride {} (now {}, fee charged: {})", role, userId, rideId, ride.getStatus(),
                ride.getCancellationFee() != null);
        return view(ride, role);
    }

    public RideResponse get(UUID userId, UUID rideId) {
        Ride ride = find(rideId);
        return view(ride, roleOf(ride, userId));
    }

    /** The user's ride in progress (as rider or as driver), or 404 when there is none. */
    public RideResponse current(UUID userId) {
        return rideRepository.findFirstByRiderIdAndStatusIn(userId, RideStatus.ACTIVE)
                .map(r -> view(r, ActorRole.RIDER))
                .or(() -> rideRepository.findFirstByDriverIdAndStatusIn(userId, RideStatus.ACTIVE)
                        .map(r -> view(r, ActorRole.DRIVER)))
                .orElseThrow(() -> ApiException.notFound("Ride in progress"));
    }

    public PageResponse<RideResponse> riderHistory(UUID riderId, Integer page, Integer size) {
        return page(rideRepository.findByRiderId(riderId,
                paging.request(page, size, Sort.by("requestedAt").descending())), ActorRole.RIDER);
    }

    // ------------------------------------------------------------------ driver

    /** Rides waiting for a driver, oldest first. Later the geo service limits this to nearby rides. */
    public PageResponse<RideResponse> rideRequests(UUID driverId, Integer page, Integer size) {
        requireApprovedDriver(driverId);
        return page(rideRepository.findByStatus(RideStatus.REQUESTED,
                paging.request(page, size, Sort.by("requestedAt").ascending())), ActorRole.DRIVER);
    }

    public PageResponse<RideResponse> driverHistory(UUID driverId, Integer page, Integer size) {
        return page(rideRepository.findByDriverId(driverId,
                paging.request(page, size, Sort.by("requestedAt").descending())), ActorRole.DRIVER);
    }

    public RideResponse accept(UUID driverId, UUID rideId) {
        DriverPlan plan = requireApprovedDriver(driverId);
        Ride ride = tx.execute(status -> {
            if (rideRepository.existsByDriverIdAndStatusIn(driverId, RideStatus.ACTIVE)) {
                throw ApiException.conflict("Finish your current ride first");
            }
            Ride r = find(rideId);
            if (r.getRiderId().equals(driverId)) {
                throw ApiException.conflict("You can't drive your own ride");
            }
            r.accept(driverId, plan, Instant.now(clock));
            event(r, driverId, ActorRole.DRIVER);
            return rideRepository.save(r);
        });
        log.info("Driver {} accepted ride {}", driverId, rideId);
        return view(ride, ActorRole.DRIVER);
    }

    public RideResponse arrived(UUID driverId, UUID rideId) {
        return driverStep(driverId, rideId, r -> r.arrive(Instant.now(clock)));
    }

    public RideResponse start(UUID driverId, UUID rideId, String pin) {
        return driverStep(driverId, rideId, r -> r.start(pin, Instant.now(clock)));
    }

    /** Ends the trip at the quoted price and records the driver's earnings for their plan. */
    public RideResponse complete(UUID driverId, UUID rideId) {
        return driverStep(driverId, rideId, r -> {
            Quote quote = quoteRepository.findById(r.getQuoteId()).orElseThrow(() -> ApiException.notFound("Quote"));
            BigDecimal earnings = pricingCalculator.driverEarnings(quote.fareBeforeFees(), quote.getBookingFee(),
                    r.getDriverPlan());
            // The airport fee is passed on to the airport, so it is neither earnings nor platform fee
            BigDecimal platformFee = quote.getTotal().subtract(quote.getAirportFee()).subtract(earnings);
            r.complete(earnings, platformFee, Instant.now(clock));
        });
    }

    // ------------------------------------------------------------------ helpers

    private RideResponse driverStep(UUID driverId, UUID rideId, java.util.function.Consumer<Ride> step) {
        Ride ride = tx.execute(status -> {
            Ride r = find(rideId);
            if (!driverId.equals(r.getDriverId())) {
                throw ApiException.notFound("Ride");
            }
            step.accept(r);
            event(r, driverId, ActorRole.DRIVER);
            return rideRepository.save(r);
        });
        log.info("Driver {} moved ride {} to {}", driverId, rideId, ride.getStatus());
        return view(ride, ActorRole.DRIVER);
    }

    private DriverPlan requireApprovedDriver(UUID driverId) {
        AccountUser driver = accountClient.getUser(driverId);
        if (!driver.isActive() || !driver.isApprovedDriver()) {
            throw ApiException.forbidden("Only approved drivers can take rides");
        }
        return DriverPlan.valueOf(driver.driver().plan());
    }

    private Ride find(UUID rideId) {
        return rideRepository.findById(rideId).orElseThrow(() -> ApiException.notFound("Ride"));
    }

    /** Rider or driver of this ride; anyone else gets 404 (we don't say the ride exists). */
    private static ActorRole roleOf(Ride ride, UUID userId) {
        if (ride.getRiderId().equals(userId)) {
            return ActorRole.RIDER;
        }
        if (userId.equals(ride.getDriverId())) {
            return ActorRole.DRIVER;
        }
        throw ApiException.notFound("Ride");
    }

    private void event(Ride ride, UUID actorId, ActorRole role) {
        rideEventRepository.save(RideEvent.builder()
                .rideId(ride.getId())
                .status(ride.getStatus())
                .actorId(actorId)
                .actorRole(role)
                .createdAt(Instant.now(clock))
                .build());
    }

    private RideResponse view(Ride ride, ActorRole viewer) {
        Quote quote = quoteRepository.findById(ride.getQuoteId()).orElseThrow(() -> ApiException.notFound("Quote"));
        return ResponseMapper.toRideResponse(ride, quote, viewer);
    }

    private PageResponse<RideResponse> page(Page<Ride> rides, ActorRole viewer) {
        Map<UUID, Quote> quotes = quoteRepository.findAllById(rides.map(Ride::getQuoteId).toList()).stream()
                .collect(Collectors.toMap(Quote::getId, Function.identity()));
        List<RideResponse> rows = rides.stream()
                .map(r -> ResponseMapper.toRideResponse(r, quotes.get(r.getQuoteId()), viewer)).toList();
        return Paging.response(rides, rows);
    }

    private String newPin() {
        StringBuilder pin = new StringBuilder();
        for (int i = 0; i < rideProperties.pinDigits(); i++) {
            pin.append(RANDOM.nextInt(10));
        }
        return pin.toString();
    }
}
