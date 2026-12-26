--liquibase formatted sql

-- Trip service schema: upfront quotes, rides, their status history and ratings.
-- Rider and driver ids are account-service user ids (no foreign keys across services).
-- Never edit a changeset after it has run anywhere: add 002-... instead.

--changeset rideapp:001-create-quotes
-- An upfront price, valid for a few minutes. Booking a ride locks it in.
CREATE TABLE quotes (
    id                      UUID PRIMARY KEY,
    rider_id                UUID,                     -- empty when the rider wasn't logged in yet
    ride_type               VARCHAR(20)   NOT NULL,
    pickup_lat              DOUBLE PRECISION NOT NULL,
    pickup_lng              DOUBLE PRECISION NOT NULL,
    pickup_address          VARCHAR(300),
    dropoff_lat             DOUBLE PRECISION NOT NULL,
    dropoff_lng             DOUBLE PRECISION NOT NULL,
    dropoff_address         VARCHAR(300),
    distance_miles          NUMERIC(8,2)  NOT NULL,
    duration_minutes        NUMERIC(8,1)  NOT NULL,
    base_fare               NUMERIC(10,2) NOT NULL,
    distance_fare           NUMERIC(10,2) NOT NULL,
    time_fare               NUMERIC(10,2) NOT NULL,
    ride_type_adjustment    NUMERIC(10,2) NOT NULL,
    surge_multiplier        NUMERIC(4,2)  NOT NULL,
    surge_amount            NUMERIC(10,2) NOT NULL,
    minimum_fare_adjustment NUMERIC(10,2) NOT NULL,
    booking_fee             NUMERIC(10,2) NOT NULL,
    airport_fee             NUMERIC(10,2) NOT NULL,
    total                   NUMERIC(10,2) NOT NULL,
    currency                VARCHAR(3)    NOT NULL,
    expires_at              TIMESTAMPTZ   NOT NULL,
    created_at              TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    version                 BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT quotes_ride_type_chk CHECK (ride_type IN ('SHARED', 'STANDARD', 'MINI_SUV', 'SUV'))
);
--rollback DROP TABLE quotes;

--changeset rideapp:001-create-rides
CREATE TABLE rides (
    id               UUID PRIMARY KEY,
    quote_id         UUID          NOT NULL UNIQUE REFERENCES quotes (id),   -- one ride per quote
    rider_id         UUID          NOT NULL,
    driver_id        UUID,
    ride_type        VARCHAR(20)   NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    pin_code         VARCHAR(10)   NOT NULL,          -- shown to the rider, typed by the driver to start
    driver_plan      VARCHAR(20),                     -- the driver's plan when they accepted
    driver_earnings  NUMERIC(10,2),                   -- set when the ride is completed
    platform_fee     NUMERIC(10,2),
    cancelled_by     VARCHAR(10),
    cancel_reason    VARCHAR(300),
    requested_at     TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    accepted_at      TIMESTAMPTZ,
    arrived_at       TIMESTAMPTZ,
    started_at       TIMESTAMPTZ,
    completed_at     TIMESTAMPTZ,
    cancelled_at     TIMESTAMPTZ,
    version          BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT rides_status_chk CHECK (status IN ('REQUESTED', 'ACCEPTED', 'DRIVER_ARRIVED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT rides_ride_type_chk CHECK (ride_type IN ('SHARED', 'STANDARD', 'MINI_SUV', 'SUV')),
    CONSTRAINT rides_driver_plan_chk CHECK (driver_plan IN ('COMMISSION', 'PRO')),
    CONSTRAINT rides_cancelled_by_chk CHECK (cancelled_by IN ('RIDER', 'DRIVER'))
);
CREATE INDEX rides_rider_idx ON rides (rider_id, requested_at DESC);
CREATE INDEX rides_driver_idx ON rides (driver_id, requested_at DESC);
CREATE INDEX rides_status_idx ON rides (status, requested_at);
--rollback DROP TABLE rides;

--changeset rideapp:001-create-ride-events
-- Every status change with who made it: the trail for support and disputes.
CREATE TABLE ride_events (
    id          UUID PRIMARY KEY,
    ride_id     UUID        NOT NULL REFERENCES rides (id),
    status      VARCHAR(20) NOT NULL,
    actor_id    UUID        NOT NULL,
    actor_role  VARCHAR(10) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT ride_events_actor_role_chk CHECK (actor_role IN ('RIDER', 'DRIVER'))
);
CREATE INDEX ride_events_ride_idx ON ride_events (ride_id, created_at);
--rollback DROP TABLE ride_events;

--changeset rideapp:001-create-ratings
CREATE TABLE ratings (
    id          UUID PRIMARY KEY,
    ride_id     UUID         NOT NULL REFERENCES rides (id),
    rater_id    UUID         NOT NULL,
    ratee_id    UUID         NOT NULL,
    rater_role  VARCHAR(10)  NOT NULL,                -- RIDER rates the driver, DRIVER rates the rider
    stars       SMALLINT     NOT NULL,
    comment     VARCHAR(500),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT ratings_stars_chk CHECK (stars BETWEEN 1 AND 5),
    CONSTRAINT ratings_rater_role_chk CHECK (rater_role IN ('RIDER', 'DRIVER')),
    CONSTRAINT ratings_once_uk UNIQUE (ride_id, rater_role)   -- each side rates once
);
CREATE INDEX ratings_ratee_idx ON ratings (ratee_id);
--rollback DROP TABLE ratings;
