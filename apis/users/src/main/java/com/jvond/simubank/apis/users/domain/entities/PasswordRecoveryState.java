package com.jvond.simubank.apis.users.domain.entities;

import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import java.time.Instant;
import java.util.UUID;

public record PasswordRecoveryState(UUID userId, Email email, Long userVersion, String digest,
                                    Instant windowStartedAt, int requests, int failedAttempts,
                                    Instant requestedAt, Instant expiresAt, Instant consumedAt, Long version) {
    public PasswordRecoveryState {
        if (userId == null || email == null || userVersion == null || userVersion < 0
                || digest == null || !digest.matches("[a-f0-9]{64}") || windowStartedAt == null
                || requestedAt == null || requestedAt.isBefore(windowStartedAt) || expiresAt == null
                || !expiresAt.equals(requestedAt.plus(PasswordRecovery.VALIDITY))
                || requests < 1 || requests > PasswordRecovery.MAX_REQUESTS
                || failedAttempts < 0 || failedAttempts > PasswordRecovery.MAX_ATTEMPTS
                || (version != null && version < 0)
                || (consumedAt != null && (consumedAt.isBefore(requestedAt) || !consumedAt.isBefore(expiresAt)))) {
            throw new InvalidUserDataException("Password recovery state is invalid.");
        }
    }

    @Override public String toString() { return "PasswordRecoveryState[redacted]"; }
}
