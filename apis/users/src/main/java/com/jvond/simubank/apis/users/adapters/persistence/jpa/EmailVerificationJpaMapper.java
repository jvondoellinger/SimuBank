package com.jvond.simubank.apis.users.adapters.persistence.jpa;

import com.jvond.simubank.apis.users.domain.entities.EmailVerification;
import com.jvond.simubank.apis.users.domain.entities.EmailVerificationState;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import java.time.temporal.ChronoUnit;

public final class EmailVerificationJpaMapper {
    private EmailVerificationJpaMapper() { }
    public static EmailVerificationJpaEntity toEntity(EmailVerification verification) {
        var state = verification.snapshot();
        var entity = new EmailVerificationJpaEntity();
        entity.userId = state.userId(); entity.email = state.email().value(); entity.digest = state.digest();
        entity.requestedAt = state.requestedAt().truncatedTo(ChronoUnit.MICROS);
        entity.expiresAt = state.expiresAt().truncatedTo(ChronoUnit.MICROS);
        entity.failedAttempts = state.failedAttempts();
        entity.consumedAt = state.consumedAt() == null ? null : state.consumedAt().truncatedTo(ChronoUnit.MICROS);
        entity.version = state.version();
        return entity;
    }
    public static EmailVerification toDomain(EmailVerificationJpaEntity entity) {
        return EmailVerification.restore(new EmailVerificationState(entity.userId, new Email(entity.email), entity.digest,
                entity.requestedAt, entity.expiresAt, entity.failedAttempts, entity.consumedAt, entity.version));
    }
}
