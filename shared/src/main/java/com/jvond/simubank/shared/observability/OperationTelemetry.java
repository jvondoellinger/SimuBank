package com.jvond.simubank.shared.observability;

import com.newrelic.api.agent.NewRelic;
import io.micrometer.core.instrument.Metrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/** Measures asynchronous completion, including wait time, failures and cancellation. */
public final class OperationTelemetry {
    public static final String REQUEST_ID = "simubank.request-id";
    private static final Logger LOG = LoggerFactory.getLogger(OperationTelemetry.class);

    private OperationTelemetry() {
    }

    public static <T> Mono<T> measure(String component, String operation, Supplier<Mono<T>> action) {
        return Mono.deferContextual(context -> {
            String requestId = context.getOrDefault(REQUEST_ID, UUID.randomUUID().toString());
            long start = System.nanoTime();
            AtomicReference<String> errorType = new AtomicReference<>("none");
            return Mono.defer(action)
                .doOnError(error -> errorType.set(error.getClass().getSimpleName()))
                .doFinally(signal -> {
                    String outcome = signal == SignalType.ON_ERROR
                        ? "error"
                        : signal == SignalType.CANCEL ? "cancelled" : "success";
                    long elapsed = System.nanoTime() - start;
                    record(component, operation, outcome, elapsed, requestId, errorType.get());
                });
        });
    }

    public static void record(
        String component,
        String operation,
        String outcome,
        long elapsed,
        String reference,
        String errorType) {
        Metrics
            .timer("simubank.operation.duration", "component", component, "operation", operation, "outcome",
                outcome)
            .record(elapsed, TimeUnit.NANOSECONDS);
        NewRelic.recordResponseTimeMetric("Custom/SimuBank/" + component + "/" + operation + "/" + outcome,
            Duration.ofNanos(elapsed).toMillis());
        if ("error".equals(outcome)) {
            LOG.warn("Operation component={} operation={} requestId={} outcome={} durationMs={} errorType={}",
                component, operation, reference, outcome, Duration.ofNanos(elapsed).toMillis(), errorType);
        } else {
            LOG.info("Operation component={} operation={} requestId={} outcome={} durationMs={}", component,
                operation, reference, outcome, Duration.ofNanos(elapsed).toMillis());
        }
    }
}
