package com.jvond.simubank.apis.payments.domain.valueobjects;

import java.time.Instant;
import java.util.UUID;

public record PixCharge(UUID senderId, String copyPaste, String qrCodeUrl, Instant expiresAt) {
    public boolean expired(Instant now) {
        return expiresAt != null && !now.isBefore(expiresAt);
    }

    public boolean canAccess(UUID actor, UUID beneficiary) {
        return actor.equals(beneficiary) || actor.equals(senderId);
    }

    @Override public String toString() { return "PixCharge[redacted]"; }
}
