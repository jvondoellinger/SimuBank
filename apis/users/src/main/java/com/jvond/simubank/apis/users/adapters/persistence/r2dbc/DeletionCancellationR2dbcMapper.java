package com.jvond.simubank.apis.users.adapters.persistence.r2dbc;

import com.jvond.simubank.apis.users.domain.entities.PasswordRecovery;
import com.jvond.simubank.apis.users.domain.entities.PasswordRecoveryState;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import java.time.temporal.ChronoUnit;

public final class DeletionCancellationR2dbcMapper {
    private DeletionCancellationR2dbcMapper() { }

    public static DeletionCancellationR2dbcEntity toEntity(PasswordRecovery recovery) {
        var state = recovery.snapshot();
        var entity = new DeletionCancellationR2dbcEntity();
        entity.userId = state.userId();
        entity.email = state.email().value();
        entity.userVersion = state.userVersion();
        entity.digest = state.digest();
        entity.windowStartedAt = state.windowStartedAt().truncatedTo(ChronoUnit.MICROS);
        entity.requests = state.requests();
        entity.failedAttempts = state.failedAttempts();
        entity.requestedAt = state.requestedAt().truncatedTo(ChronoUnit.MICROS);
        entity.expiresAt = state.expiresAt().truncatedTo(ChronoUnit.MICROS);
        entity.consumedAt = state.consumedAt() == null ? null : state.consumedAt().truncatedTo(ChronoUnit.MICROS);
        entity.version = state.version();
        return entity;
    }

    public static PasswordRecovery toDomain(DeletionCancellationR2dbcEntity entity) {
        return PasswordRecovery.restore(new PasswordRecoveryState(entity.userId, new Email(entity.email),
                entity.userVersion, entity.digest, entity.windowStartedAt, entity.requests, entity.failedAttempts,
                entity.requestedAt, entity.expiresAt, entity.consumedAt, entity.version));
    }
}
