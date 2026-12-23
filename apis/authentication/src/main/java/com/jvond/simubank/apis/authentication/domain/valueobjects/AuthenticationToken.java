package com.jvond.simubank.apis.authentication.domain.valueobjects;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record AuthenticationToken(UUID userId, UUID sessionId, long sessionNumber, UUID tokenId,
                                  TokenKind kind, long accountVersion, Instant issuedAt, Instant expiresAt,
                                  Instant sessionExpiresAt) {
    public AuthenticationToken {
        Objects.requireNonNull(userId);
        Objects.requireNonNull(sessionId);
        Objects.requireNonNull(tokenId);
        Objects.requireNonNull(kind);
        Objects.requireNonNull(issuedAt);
        Objects.requireNonNull(expiresAt);
        Objects.requireNonNull(sessionExpiresAt);
        if (sessionNumber < 1 || accountVersion < 0 || !expiresAt.isAfter(issuedAt)
                || expiresAt.isAfter(sessionExpiresAt)) {
            throw new IllegalArgumentException("Invalid token claims.");
        }
    }

    @Override public String toString() { return "AuthenticationToken[redacted]"; }
}
