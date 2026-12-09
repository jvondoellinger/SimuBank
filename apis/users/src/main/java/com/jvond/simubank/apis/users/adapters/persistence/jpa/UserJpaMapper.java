package com.jvond.simubank.apis.users.adapters.persistence.jpa;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.aggregates.UserState;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.apis.users.domain.valueobjects.PasswordHash;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public final class UserJpaMapper {
    private UserJpaMapper() {
    }

    public static UserJpaEntity toEntity(User user) {
        UserState state = user.snapshot();
        UserJpaEntity entity = new UserJpaEntity();
        entity.id = state.id();
        entity.email = state.email().value();
        entity.displayName = state.displayName();
        entity.status = state.status();
        entity.createdAt = micros(state.createdAt());
        entity.updatedAt = micros(state.updatedAt());
        entity.deactivatedAt = micros(state.deactivatedAt());
        entity.deletionRequestedAt = micros(state.deletionRequestedAt());
        entity.deletionScheduledAt = micros(state.deletionScheduledAt());
        entity.statusBeforeBlocking = state.statusBeforeBlocking();
        entity.statusBeforeDeletion = state.statusBeforeDeletion();
        entity.version = state.version();
        entity.passwordHash = state.passwordHash() == null ? null : state.passwordHash().value();
        entity.passwordUpdatedAt = micros(state.passwordUpdatedAt());
        return entity;
    }

    public static User toDomain(UserJpaEntity entity) {
        return User.restore(new UserState(entity.id, new Email(entity.email), entity.displayName, entity.status,
                entity.createdAt, entity.updatedAt, entity.deactivatedAt, entity.deletionRequestedAt,
                entity.deletionScheduledAt, entity.statusBeforeBlocking, entity.statusBeforeDeletion, entity.version,
                entity.passwordHash == null ? null : new PasswordHash(entity.passwordHash), entity.passwordUpdatedAt));
    }

    private static Instant micros(Instant value) {
        return value == null ? null : value.truncatedTo(ChronoUnit.MICROS);
    }
}
