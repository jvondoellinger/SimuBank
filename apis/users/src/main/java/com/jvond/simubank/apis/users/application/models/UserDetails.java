package com.jvond.simubank.apis.users.application.models;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import java.time.Instant;
import java.util.UUID;

public record UserDetails(
    UUID id,
    String email,
    String displayName,
    UserStatus status,
    Instant createdAt,
    Instant updatedAt,
    Instant deactivatedAt,
    Instant deletionRequestedAt,
    Instant deletionScheduledAt,
    Long version) {
    public static UserDetails from(User user) {
        return new UserDetails(user.getId(), user.getEmail().value(), user.getDisplayName(), user.getStatus(),
            user.getCreatedAt(), user.getUpdatedAt(), user.getDeactivatedAt().orElse(null),
            user.getDeletionRequestedAt().orElse(null), user.getDeletionScheduledAt().orElse(null),
            user.snapshot().version());
    }
}
