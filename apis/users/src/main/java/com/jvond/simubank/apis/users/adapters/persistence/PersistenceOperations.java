package com.jvond.simubank.apis.users.adapters.persistence;

import com.jvond.simubank.apis.users.domain.exceptions.ImmediateUserDeletionException;
import com.jvond.simubank.shared.exceptions.RepositoryReadException;
import com.jvond.simubank.shared.exceptions.RepositoryWriteException;
import org.slf4j.Logger;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

final class PersistenceOperations {
    private PersistenceOperations() {
    }

    static <T> Mono<T> mono(Logger log, PersistenceOperation operation, Supplier<Mono<T>> action) {
        return Mono.defer(() -> {
            var attempt = new Attempt(log, operation);
            return Mono.defer(action)
                .doOnSuccess(value -> attempt.complete(value == null || Boolean.FALSE.equals(value) ? 0 : 1))
                .onErrorMap(attempt::failed)
                .doFinally(attempt::finished);
        });
    }

    static <T> Flux<T> flux(Logger log, PersistenceOperation operation, Supplier<Flux<T>> action) {
        return Flux.defer(() -> {
            var attempt = new Attempt(log, operation);
            var count = new AtomicLong();
            return Flux.defer(action)
                .doOnNext(value -> count.incrementAndGet())
                .doOnComplete(() -> attempt.complete(count.get()))
                .onErrorMap(attempt::failed)
                .doFinally(attempt::finished);
        });
    }

    private static final class Attempt {
        private final Logger log;
        private final PersistenceOperation operation;
        private final UUID id = UUID.randomUUID();
        private final long started = System.nanoTime();

        Attempt(Logger log, PersistenceOperation operation) {
            this.log = log;
            this.operation = operation;
            log.info("User persistence operation={} operationId={} outcome=started", operation, id);
        }

        void complete(long count) {
            log.info("User persistence operation={} operationId={} outcome={} resultCount={} durationMs={}",
                operation, id, count == 0 ? "not_found" : "completed", count, elapsed());
        }

        Throwable failed(Throwable error) {
            if (error instanceof ImmediateUserDeletionException) {
                log.warn("User persistence operation={} operationId={} outcome=rejected durationMs={}", operation,
                    id, elapsed());
                return error;
            }
            log.error("User persistence operation={} operationId={} outcome=failed errorType={} durationMs={}",
                operation, id, error.getClass().getName(), elapsed());
            return operation.isWrite()
                ? new RepositoryWriteException("Could not persist user data.", error)
                : new RepositoryReadException("Could not read user data.", error);
        }

        void finished(SignalType signal) {
            if (signal == SignalType.CANCEL) {
                log.warn("User persistence operation={} operationId={} outcome=cancelled durationMs={}", operation,
                    id, elapsed());
            }
        }

        long elapsed() {
            return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        }
    }
}
