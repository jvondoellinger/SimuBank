package com.jvond.simubank.apis.users.adapters.persistence.r2dbc;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Table;
import java.time.Instant;
import java.util.UUID;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;

@Table(name = "users", schema = "simubank")
public class UserR2dbcEntity {
    @Id
    UUID id;
    String email;
    String displayName;
    UserStatus status;
    Instant createdAt;
    Instant updatedAt;
    Instant deactivatedAt;
    Instant deletionRequestedAt;
    Instant deletionScheduledAt;
    UserStatus statusBeforeBlocking;
    UserStatus statusBeforeDeletion;
    String passwordHash;
    Instant passwordUpdatedAt;
    @Version
    Long version;

    protected UserR2dbcEntity() {
    }
}
