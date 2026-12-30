package com.jvond.simubank.apis.users.adapters.persistence.r2dbc;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Table;
import java.time.Instant;
import java.util.UUID;

@Table(name = "user_deletion_cancellations", schema = "simubank")
public class DeletionCancellationR2dbcEntity {
    @Id
    UUID userId;
    String email;
    Long userVersion;
    String digest;
    Instant windowStartedAt;
    int requests;
    int failedAttempts;
    Instant requestedAt;
    Instant expiresAt;
    Instant consumedAt;
    @Version
    Long version;

    protected DeletionCancellationR2dbcEntity() {
    }
}
