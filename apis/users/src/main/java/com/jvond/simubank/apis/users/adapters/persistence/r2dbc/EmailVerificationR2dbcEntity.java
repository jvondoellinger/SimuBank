package com.jvond.simubank.apis.users.adapters.persistence.r2dbc;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Table;
import java.time.Instant;
import java.util.UUID;

@Table(name = "user_email_verifications", schema = "simubank")
public class EmailVerificationR2dbcEntity {
    @Id
    UUID userId;
    String email;
    String digest;
    Instant requestedAt;
    Instant expiresAt;
    int failedAttempts;
    Instant consumedAt;
    @Version
    Long version;

    protected EmailVerificationR2dbcEntity() {
    }
}
