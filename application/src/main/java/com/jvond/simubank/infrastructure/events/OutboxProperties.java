package com.jvond.simubank.infrastructure.events;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import java.time.Duration;

@ConfigurationProperties("banking.events")
public record OutboxProperties(@DefaultValue("true") boolean enabled,
        @DefaultValue("1s") Duration pollInterval, @DefaultValue("5m") Duration lease,
        @DefaultValue("30s") Duration operationTimeout, @DefaultValue("10s") Duration retryDelay,
        @DefaultValue("10") int batchSize, @DefaultValue("20") int maxAttempts) {
    public OutboxProperties {
        if (pollInterval.isZero() || pollInterval.isNegative() || retryDelay.isZero() || retryDelay.isNegative()
                || operationTimeout.isZero() || operationTimeout.isNegative()
                || lease.compareTo(operationTimeout) <= 0 || batchSize < 1 || batchSize > 100 || maxAttempts < 1) {
            throw new IllegalArgumentException("Invalid event outbox configuration.");
        }
    }
}
