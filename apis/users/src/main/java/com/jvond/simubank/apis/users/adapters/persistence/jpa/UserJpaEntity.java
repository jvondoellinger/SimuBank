package com.jvond.simubank.apis.users.adapters.persistence.jpa;

import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(name = "uk_users_email", columnNames = "email"))
public class UserJpaEntity {
    @Id
    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(nullable = false, columnDefinition = "binary(16)")
    UUID id;

    @Column(nullable = false, length = 254)
    String email;

    @Column(name = "display_name", nullable = false, length = 100)
    String displayName;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 32)
    UserStatus status;

    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "datetime(6)")
    Instant createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "datetime(6)")
    Instant updatedAt;

    @Column(name = "deactivated_at", columnDefinition = "datetime(6)")
    Instant deactivatedAt;

    @Column(name = "deletion_requested_at", columnDefinition = "datetime(6)")
    Instant deletionRequestedAt;

    @Column(name = "deletion_scheduled_at", columnDefinition = "datetime(6)")
    Instant deletionScheduledAt;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status_before_blocking", length = 32)
    UserStatus statusBeforeBlocking;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status_before_deletion", length = 32)
    UserStatus statusBeforeDeletion;

    @Column(name = "password_hash", length = 512)
    String passwordHash;

    @Column(name = "password_updated_at", columnDefinition = "datetime(6)")
    Instant passwordUpdatedAt;

    @Version
    @Column(nullable = false)
    Long version;

    protected UserJpaEntity() {
    }
}
