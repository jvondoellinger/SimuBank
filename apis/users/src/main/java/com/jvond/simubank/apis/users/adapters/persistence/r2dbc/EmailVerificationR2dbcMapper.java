package com.jvond.simubank.apis.users.adapters.persistence.r2dbc;

import com.jvond.simubank.apis.users.domain.entities.EmailVerification;
import com.jvond.simubank.apis.users.domain.entities.EmailVerificationState;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import java.time.temporal.ChronoUnit;

public final class EmailVerificationR2dbcMapper {
    private EmailVerificationR2dbcMapper() {
    }

    public static EmailVerificationR2dbcEntity toEntity(EmailVerification verification) {
        var state = verification.snapshot();
        var entity = new EmailVerificationR2dbcEntity();
        entity.userId = state.userId();
        entity.email = state.email().value();
        entity.digest = state.digest();
        entity.requestedAt = state.requestedAt().truncatedTo(ChronoUnit.MICROS);
        entity.expiresAt = state.expiresAt().truncatedTo(ChronoUnit.MICROS);
        entity.failedAttempts = state.failedAttempts();
        entity.consumedAt = state.consumedAt() == null ? null : state.consumedAt().truncatedTo(ChronoUnit.MICROS);
        entity.version = state.version();
        return entity;
    }

    public static EmailVerification toDomain(EmailVerificationR2dbcEntity entity) {
        return EmailVerification
            .restore(new EmailVerificationState(entity.userId, new Email(entity.email), entity.digest,
                entity.requestedAt, entity.expiresAt, entity.failedAttempts, entity.consumedAt, entity.version));
    }
}
