package com.jvond.simubank.apis.payments.domain.valueobjects;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import java.time.Duration;
import java.time.Instant;

public record ProviderRetryPolicy(int maxAttempts, Duration maxAge) {
    private static final Duration PROVIDER_KEY_MINIMUM_RETENTION = Duration.ofHours(24);

    public ProviderRetryPolicy {
        if (maxAttempts < 1 || maxAge == null || maxAge.isNegative() || maxAge.isZero()
            || maxAge.compareTo(PROVIDER_KEY_MINIMUM_RETENTION) >= 0) {
            throw new IllegalArgumentException("INVALID_PROVIDER_RETRY_POLICY");
        }
    }

    public boolean allows(Payment payment, int attempt, Instant now) {
        Instant started = payment.status() == Payment.Status.REFUND_PENDING
            ? payment.updatedAt()
            : payment.createdAt();
        return attempt <= maxAttempts && now.isBefore(started.plus(maxAge));
    }
}
