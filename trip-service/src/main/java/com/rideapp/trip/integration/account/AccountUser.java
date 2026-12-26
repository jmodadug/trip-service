package com.rideapp.trip.integration.account;

import java.util.UUID;

/**
 * The parts of an account-service user this service needs (other fields in the response are ignored).
 * driver is null for users who never applied to drive.
 */
public record AccountUser(UUID id, String status, String role, boolean profileComplete, Driver driver) {

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }

    public boolean isApprovedDriver() {
        return driver != null && "APPROVED".equals(driver.approvalStatus());
    }

    public record Driver(String plan, String approvalStatus) {
    }
}
