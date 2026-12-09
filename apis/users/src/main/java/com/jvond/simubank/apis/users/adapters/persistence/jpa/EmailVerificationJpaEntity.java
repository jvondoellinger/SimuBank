package com.jvond.simubank.apis.users.adapters.persistence.jpa;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_email_verifications")
public class EmailVerificationJpaEntity {
    @Id @JdbcTypeCode(SqlTypes.BINARY) @Column(name = "user_id", columnDefinition = "binary(16)") UUID userId;
    @Column(nullable = false, length = 254) String email;
    @Column(nullable = false, length = 64) String digest;
    @Column(name = "requested_at", nullable = false, columnDefinition = "datetime(6)") Instant requestedAt;
    @Column(name = "expires_at", nullable = false, columnDefinition = "datetime(6)") Instant expiresAt;
    @Column(name = "failed_attempts", nullable = false) int failedAttempts;
    @Column(name = "consumed_at", columnDefinition = "datetime(6)") Instant consumedAt;
    @Version @Column(nullable = false) Long version;
    protected EmailVerificationJpaEntity() { }
}
