package com.jvond.simubank.infrastructure.jobs;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import java.time.Duration;

@ConfigurationProperties("banking.jobs")
record JobQueueProperties(@DefaultValue("amqp://simubank:simubank_local_dev@127.0.0.1:5672") String uri,
                          @DefaultValue("simubank.jobs") String prefix,
                          @DefaultValue("5s") Duration connectTimeout,
                          @DefaultValue("10s") Duration confirmTimeout,
                          @DefaultValue("90s") Duration runTimeout,
                          @DefaultValue("20s") Duration itemTimeout) {
    JobQueueProperties {
        if (uri == null || uri.isBlank() || prefix == null || !prefix.matches("[a-zA-Z0-9._-]{1,100}")
                || connectTimeout.isZero() || connectTimeout.isNegative() || confirmTimeout.isZero() || confirmTimeout.isNegative()
                || runTimeout.isZero() || runTimeout.isNegative() || itemTimeout.isZero() || itemTimeout.isNegative())
            throw new IllegalArgumentException("Invalid RabbitMQ job configuration.");
    }
    @Override public String toString() { return "JobQueueProperties[redacted]"; }
}
