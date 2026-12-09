package com.jvond.simubank.apis.users.domain.entities;

import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import java.time.Instant;
import java.util.UUID;

public record EmailVerificationState(UUID userId, Email email, String digest, Instant requestedAt,
                                     Instant expiresAt, int failedAttempts, Instant consumedAt, Long version) {
    public EmailVerificationState {
        if (userId == null || email == null || digest == null || !digest.matches("[a-f0-9]{64}")
                || requestedAt == null || expiresAt == null || !expiresAt.equals(requestedAt.plus(EmailVerification.VALIDITY))
                || failedAttempts < 0 || failedAttempts > EmailVerification.MAX_ATTEMPTS
                || (version != null && version < 0)
                || (consumedAt != null && (consumedAt.isBefore(requestedAt) || !consumedAt.isBefore(expiresAt)))) {
            throw new InvalidUserDataException("Email verification state is invalid.");
        }
    }
}
