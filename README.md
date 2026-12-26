# trip-service

Trips for the ride-hailing platform: upfront fare quotes, booking, the ride from request to completion,
ride history and ratings. Java 21 · Spring Boot 4 · Gradle · PostgreSQL · Liquibase

## Run it locally

You need JDK 21 and PostgreSQL with a `rideapp` database. The service keeps its tables in its own schema,
**`trips`**, and creates it on startup. Set your Postgres login in `application.yml` (never commit a real
password) or with `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD`.

```bash
./gradlew bootRun --args='--spring.profiles.active=local'   # http://localhost:8082/swagger-ui.html
cicd/scripts/run-unit-tests.sh
```

Booking and accepting rides ask **account-service** (http://localhost:8081) about the rider and driver,
so run it too.

## The ride flow

| Step | Who | Endpoint | Status after |
|---|---|---|---|
| Get a price (no login needed) | rider | `POST /v1/quotes` | — |
| Book at that price | rider | `POST /v1/rides` `{quoteId}` | REQUESTED (rider gets a 4-digit PIN) |
| See waiting rides | driver | `GET /v1/driver/ride-requests` | — |
| Accept | driver | `POST /v1/rides/{id}/accept` | ACCEPTED |
| Arrived at pickup | driver | `POST /v1/rides/{id}/arrived` | DRIVER_ARRIVED |
| Start with the rider's PIN | driver | `POST /v1/rides/{id}/start` `{pin}` | IN_PROGRESS |
| Complete | driver | `POST /v1/rides/{id}/complete` | COMPLETED (earnings recorded) |
| Rate each other | both | `POST /v1/rides/{id}/ratings` `{stars, comment}` | — |
| Cancel | rider: until the trip starts, ride ends · driver: before the trip starts, ride waits for another driver | `POST /v1/rides/{id}/cancel` | CANCELLED / REQUESTED |

Also: `GET /v1/rides/current` (ride in progress), `GET /v1/rides` (rider history), `GET /v1/driver/rides`
(driver history with earnings), `GET /v1/rides/{id}`. Lists are paged (`?page=0&size=20`).
All endpoints except quotes take the user id in the `X-User-Id` header until auth is back.

Rules: one ride in progress per rider and per driver; only riders who finished sign-up can book; only approved
drivers can see and accept rides; if two drivers accept at once, the second gets 409.

## Pricing (`app.pricing` in application.yml)

```
trip  = ($2.00 base + $1.40 × miles + $0.25 × minutes) × ride-type multiplier
surge = trip × (surge − 1), surge capped at 1.5×
fare  = at least $7.50
total = fare + $2.00 booking fee + $2.00 airport fee (pickup or drop-off at XNA)
```

The price is quoted upfront and valid for 5 minutes; the rider pays exactly the quoted total.

Driver earnings (`app.earnings`): COMMISSION plan earns the fare minus 16%; PRO plan ($50/month) keeps the
whole fare. The booking and airport fees go to the platform.

Until the geo service exists, distance = straight line × 1.3 and time = distance at 25 mph (`app.route-estimate`).

## Code layout

Same as account-service: `config`, `constants`, `controller`, `service` (PricingCalculator, QuoteService,
RideService, RatingService), `repository`, `entity` (Quote, Ride, RideEvent, Rating), `mapper`, `exception`,
`integration` (`account` client, `route` estimate, `http` standard service client), `util`.

## CI/CD

Same scripts as account-service (`cicd/scripts`): set version, run tests, build jar + Docker image
(`ghcr.io/jmodadug/trip-service:<version>`), push the image on main.
