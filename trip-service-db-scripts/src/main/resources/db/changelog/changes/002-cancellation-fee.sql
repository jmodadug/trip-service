--liquibase formatted sql

-- Late-cancellation fee: charged when the rider cancels more than app.cancellation.free-window after a
-- driver accepted. driver_earnings and platform_fee hold the driver's and the platform's share of it.

--changeset rideapp:002-rides-cancellation-fee
ALTER TABLE rides ADD COLUMN cancellation_fee NUMERIC(10,2);
--rollback ALTER TABLE rides DROP COLUMN cancellation_fee;
