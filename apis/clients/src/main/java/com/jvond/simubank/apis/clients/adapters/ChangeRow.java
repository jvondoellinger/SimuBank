package com.jvond.simubank.apis.clients.adapters;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table(name = "client_changes", schema = "simubank")
record ChangeRow(
    @Id UUID requestId,
    UUID clientId,
    UUID userId,
    long contactVersion,
    String proposal,
    Instant createdAt,
    Instant expiresAt,
    int attempts) {

    @Override
    public String toString() {
        return "ChangeRow[redacted]";
    }
}
