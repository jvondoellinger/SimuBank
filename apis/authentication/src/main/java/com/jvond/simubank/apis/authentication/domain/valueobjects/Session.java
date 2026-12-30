package com.jvond.simubank.apis.authentication.domain.valueobjects;
import java.util.UUID;

public record Session(
    UUID userId,
    UUID sessionId,
    long sessionNumber,
    long accountVersion,
    long startedAt,
    long sessionExpiresAt,
    UUID accessId,
    long accessExpiresAt,
    UUID refreshId,
    long refreshExpiresAt,
    long issuedAt,
    long renewAt) {
    @Override
    public String toString() {
        return "Session[redacted]";
    }
}
