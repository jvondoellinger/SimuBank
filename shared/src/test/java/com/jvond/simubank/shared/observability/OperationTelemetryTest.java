package com.jvond.simubank.shared.observability;

import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class OperationTelemetryTest {
    @Test
    void measuresActualSubscriptionTimeAndOutcomes() {
        var registry = new SimpleMeterRegistry();
        Metrics.addRegistry(registry);
        try {
            var measured = OperationTelemetry.measure("test", "delayed", () -> Mono.delay(Duration.ofMillis(30)));
            assertNull(registry.find("simubank.operation.duration").tag("operation", "delayed").timer());
            measured.block();
            StepVerifier
                .create(
                    OperationTelemetry.measure("test", "rejected", () -> Mono.error(new IllegalStateException())))
                .expectError(IllegalStateException.class)
                .verify();
            var subscription = OperationTelemetry.measure("test", "cancelled", Mono::never).subscribe();
            subscription.dispose();
            org.awaitility.Awaitility.await()
                .atMost(Duration.ofSeconds(2))
                .until(() -> registry.find("simubank.operation.duration")
                    .tags("operation", "delayed", "outcome", "success")
                    .timer() != null);
            var success = registry.find("simubank.operation.duration")
                .tags("operation", "delayed", "outcome", "success")
                .timer();
            assertNotNull(success);
            assertEquals(1, success.count());
            assertTrue(success.totalTime(TimeUnit.MILLISECONDS) >= 25);
            assertEquals(1,
                registry.find("simubank.operation.duration")
                    .tags("operation", "rejected", "outcome", "error")
                    .timer()
                    .count());
            assertEquals(1,
                registry.find("simubank.operation.duration")
                    .tags("operation", "cancelled", "outcome", "cancelled")
                    .timer()
                    .count());
        } finally {
            Metrics.removeRegistry(registry);
            registry.close();
        }
    }
}
