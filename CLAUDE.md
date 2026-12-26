# CLAUDE.md

Guidance for Claude Code (and new developers) working in this repo.

## What this is
`trip-service`: fare quotes, booking, the ride's status from request to completion, ride history and ratings
for the ride-hailing platform. REST under `/v1`. Built from the account-service template (same standards).

Talks to **account-service** (`app.services.account-service-url`) to check riders (active, sign-up finished) and
drivers (approved, plan). Until the geo service exists, distance and time are estimated (`StraightLineRouteEstimator`).

**Auth is switched off for now**, as in account-service: the user id comes from the `X-User-Id` header.

Java 21 · Spring Boot 4.1 · Gradle (wrapper) · PostgreSQL 17 · Liquibase · Lombok · springdoc (Swagger)

## Modules
| Module | What goes in it |
|---|---|
| `trip-service-contract` | Request/response records (`com.rideapp.trip.model`) and enums. No Spring, no entities. |
| `trip-service-db-scripts` | Liquibase changelogs in `src/main/resources/db/changelog` (master XML + formatted-SQL files in `changes/`). |
| `trip-service` | The Spring Boot app: config, constants, controller, service, repository, entity, mapper, exception, integration, util. |

## Commands
```bash
# needs PostgreSQL: database rideapp on localhost:5432 (login in application.yml or SPRING_DATASOURCE_* env vars)
./gradlew bootRun --args='--spring.profiles.active=local'   # API on :8082, Swagger at /swagger-ui.html
cicd/scripts/run-unit-tests.sh                              # all tests (needs the Postgres above)
./gradlew build                                             # compile + test + jars
```

## Rules
- Work on branch `feature-initial-code-setup` unless told otherwise; open a PR to `main` (CI runs on PRs).
- Controllers are thin: validate, call a service, return a model. They never touch repositories or entities.
- Services hold the logic and never return entities; map with `ResponseMapper`.
- Request/response classes are Java records in `model` (records already have `toString`; override it to mask secrets such as login codes). Null fields are left out of JSON (`spring.jackson.default-property-inclusion: non_null`).
- Entities are classes with Lombok `@Getter`, `@Builder` (+ `@Builder.Default` for fields with a default), `@NoArgsConstructor(access = PROTECTED)`, `@AllArgsConstructor(access = PRIVATE)`, and `@Setter` only on fields that may change. Create them with `X.builder()...build()`. No `@Data`/`@ToString` on entities.
- Writes that touch more than one table (a ride + its ride event) run in `TransactionTemplate.execute(...)`, and calls to other services happen **before** the transaction starts, never inside it. Single-table methods call `repository.save(...)` explicitly.
- Logging: `@Slf4j`, never `LoggerFactory`. Log business events at INFO with **ids only** (user, ride, quote, rating ids). Never log phone numbers, names, emails, PINs, addresses, coordinates, request bodies or query strings. Every line carries the request id (`X-Request-Id`, set by `RequestLoggingFilter`).
- Paths live in `constants/ApiPaths`. Every business setting or limit lives in `application.yml` under `app.*`, read through a `@ConfigurationProperties` record in `config/` (`PricingProperties`, `EarningsProperties`, `CancellationProperties`, `RouteEstimateProperties`, `RideProperties`, `ServicesProperties`, `PagingProperties`, `HttpClientProperties`). No hard-coded limits in code; the only exception is `@Size` limits that mirror database column sizes (annotations need constants). Other environments override values with env vars like `SPRING_DATASOURCE_PASSWORD`. Never put a real password in `application.yml`: the repo is public.
- Lombok everywhere: `@RequiredArgsConstructor` for Spring beans (final fields, no hand-written constructors), `@NoArgsConstructor(access = PRIVATE)` for static helper classes.
- Controllers return JSON by default; don't add `produces` unless an endpoint returns something else. Add `consumes` only for non-JSON bodies (multipart uploads).
- **One schema per service** in the shared `rideapp` database (this one: `trips`, `app.database.schema`). Connections, Hibernate and Liquibase (including its history tables) all use it; `DatabaseSchemaInitializer` creates it on startup. Never read or write another service's schema: call that service instead.
- Every entity that can change has `@Version private Long version;` (optimistic locking). A stale save fails with 409 "changed by someone else".
- Lists that can grow take `?page=0&size=20` and return `PageResponse` (size defaults to `app.paging.default-size`, capped at `app.paging.max-size`). Small, bounded lists (a user's saved places, vehicles, documents) stay plain lists.
- Calls to other services go through `integration/http/ServiceClientFactory` only (timeouts, X-Request-Id passed on, one log line per call, retries for GET only). One small client class per service in `integration/<service>/`. Never retry POST/PUT/PATCH/DELETE.
- Schema changes: add `changes/NNN-description.sql` (formatted SQL, `--changeset rideapp:NNN-...` with `--rollback`) and include it in `db.changelog-master.xml`. Never edit a changeset that has already run.
- Browsers may call the API only from the websites in `app.cors.allowed-origins` (`CorsConfig`, `CorsProperties`). Add a web app's address there; never allow `*`.
- Errors: throw `ApiException`; `GlobalExceptionHandler` turns it into problem JSON.
- Every endpoint gets `@Operation(summary = ...)`. Until auth is back, take the user id with `@RequestHeader(ApiPaths.USER_ID_HEADER) UUID userId`.
- After adding or changing a dependency, run `./gradlew resolveAndLockAll --write-locks` and commit the changed `gradle.lockfile`s.
- Never commit secrets (`.env*` is ignored).
- Add or update tests in `TripFlowTest` (MockMvc against real Postgres) for every endpoint change.
- Ride status changes only through the methods on `Ride` (accept, arrive, start, complete, cancelByRider, releaseByDriver); each checks the current status. Every change also writes a `RideEvent`.
- Money is `BigDecimal`, rounded to cents (HALF_UP) per part; the fare total is the sum of its rounded parts. The formula lives only in `PricingCalculator`, with a unit test for every rule.
- The PIN is shown only to the rider, earnings and platform fee only to the driver (`ResponseMapper.toRideResponse`).
