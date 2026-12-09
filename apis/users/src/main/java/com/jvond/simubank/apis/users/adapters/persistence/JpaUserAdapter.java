package com.jvond.simubank.apis.users.adapters.persistence;

import com.jvond.simubank.apis.users.adapters.persistence.jpa.JpaUserRepository;
import com.jvond.simubank.apis.users.adapters.persistence.jpa.UserJpaMapper;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.exceptions.ImmediateUserDeletionException;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.apis.users.domain.ports.UserDeletionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.exceptions.RepositoryReadException;
import com.jvond.simubank.shared.exceptions.RepositoryWriteException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;
import reactor.core.scheduler.Scheduler;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Repository
public class JpaUserAdapter implements UserRepository, UserDeletionRepository {
    private static final Logger LOG = LoggerFactory.getLogger(JpaUserAdapter.class);

    private final JpaUserRepository repository;
    private final Scheduler scheduler;

    public JpaUserAdapter(JpaUserRepository repository,
                          @Qualifier("usersPersistenceScheduler") Scheduler scheduler) {
        this.repository = repository;
        this.scheduler = scheduler;
    }

    @Override
    public Mono<User> save(User user) {
        return execute(Operation.SAVE,
                () -> UserJpaMapper.toDomain(repository.saveAndFlush(UserJpaMapper.toEntity(user))));
    }

    @Override
    public Mono<User> findById(UUID id) {
        return execute(Operation.FIND_BY_ID,
                () -> repository.findById(Objects.requireNonNull(id)).map(UserJpaMapper::toDomain).orElse(null));
    }

    @Override
    public Flux<User> findAll() {
        return execute(Operation.FIND_ALL,
                () -> repository.findAll().stream().map(UserJpaMapper::toDomain).toList())
                .flatMapMany(Flux::fromIterable);
    }

    @Override
    public Mono<Boolean> existsById(UUID id) {
        return execute(Operation.EXISTS_BY_ID, () -> repository.existsById(Objects.requireNonNull(id)));
    }

    @Override
    public Mono<User> findByEmail(Email email) {
        return execute(Operation.FIND_BY_EMAIL,
                () -> repository.findByEmail(email.value()).map(UserJpaMapper::toDomain).orElse(null));
    }

    @Override
    public Mono<Boolean> existsByEmail(Email email) {
        return execute(Operation.EXISTS_BY_EMAIL, () -> repository.existsByEmail(email.value()));
    }

    @Override
    public Flux<User> findByStatus(UserStatus status) {
        return execute(Operation.FIND_BY_STATUS,
                () -> repository.findByStatus(Objects.requireNonNull(status)).stream()
                        .map(UserJpaMapper::toDomain).toList()).flatMapMany(Flux::fromIterable);
    }

    @Override
    public Flux<User> findPage(UserStatus status, int page, int size) {
        return execute(Operation.FIND_PAGE, () -> {
            if (page < 0 || size < 1 || size > 100) { throw new IllegalArgumentException("Invalid page bounds."); }
            PageRequest request = PageRequest.of(page, size, Sort.by("createdAt", "id"));
            return (status == null ? repository.findAll(request).getContent() : repository.findByStatus(status, request))
                    .stream().map(UserJpaMapper::toDomain).toList();
        }).flatMapMany(Flux::fromIterable);
    }

    @Override
    public Flux<User> findDueForDeletion(int limit) {
        return execute(Operation.FIND_DUE_BATCH, () -> {
            if (limit < 1 || limit > 500) { throw new IllegalArgumentException("Invalid deletion batch size."); }
            return repository.findByStatusAndDeletionScheduledAtLessThanEqual(UserStatus.DELETION_SCHEDULED,
                    Instant.now().truncatedTo(ChronoUnit.MICROS), PageRequest.of(0, limit, Sort.by("deletionScheduledAt", "id")))
                    .stream().map(UserJpaMapper::toDomain).toList();
        }).flatMapMany(Flux::fromIterable);
    }

    @Override
    public Mono<Boolean> deleteIfDue(User candidate) {
        return execute(Operation.PURGE, () -> candidate.isDeletionDue()
                && repository.deleteIfDue(candidate.getId(), Objects.requireNonNull(candidate.snapshot().version()),
                UserStatus.DELETION_SCHEDULED, Instant.now().truncatedTo(ChronoUnit.MICROS)) == 1);
    }

    @Override
    public Flux<User> findDueForDeletion(Instant cutoff) {
        return execute(Operation.FIND_DUE_FOR_DELETION,
                () -> repository.findByStatusAndDeletionScheduledAtLessThanEqual(
                        UserStatus.DELETION_SCHEDULED, Objects.requireNonNull(cutoff).truncatedTo(ChronoUnit.MICROS)).stream()
                        .map(UserJpaMapper::toDomain).toList()).flatMapMany(Flux::fromIterable);
    }

    @Override
    public Mono<Void> deleteById(UUID id) {
        return execute(Operation.DELETE_BY_ID, () -> {
            throw new ImmediateUserDeletionException();
        });
    }

    private <T> Mono<T> execute(Operation operation, Supplier<T> action) {
        return Mono.defer(() -> {
            UUID operationId = UUID.randomUUID();
            long started = System.nanoTime();
            LOG.info("User persistence operation={} operationId={} outcome=started", operation, operationId);
            return Mono.fromCallable(action::get)
                    .subscribeOn(scheduler)
                    .doOnSuccess(value -> LOG.info(
                            "User persistence operation={} operationId={} outcome={} resultCount={} durationMs={}",
                            operation, operationId, outcome(value), resultCount(value), elapsed(started)))
                    .onErrorMap(error -> {
                        if (error instanceof ImmediateUserDeletionException) {
                            LOG.warn("User persistence operation={} operationId={} outcome=rejected durationMs={}",
                                    operation, operationId, elapsed(started));
                            return error;
                        }
                        LOG.error("User persistence operation={} operationId={} outcome=failed errorType={} durationMs={}",
                                operation, operationId, error.getClass().getName(), elapsed(started));
                        return operation == Operation.SAVE || operation == Operation.DELETE_BY_ID || operation == Operation.PURGE
                                ? new RepositoryWriteException("Could not persist the user.", error)
                                : new RepositoryReadException("Could not read users.", error);
                    })
                    .doFinally(signal -> {
                        if (signal == SignalType.CANCEL) {
                            LOG.warn("User persistence operation={} operationId={} outcome=cancelled durationMs={} "
                                            + "detail=In-flight_JDBC_may_still_complete",
                                    operation, operationId, elapsed(started));
                        }
                    });
        });
    }

    private static String outcome(Object value) {
        return resultCount(value) == 0 ? "not_found" : "completed";
    }

    private static int resultCount(Object value) {
        if (value == null || Boolean.FALSE.equals(value)) {
            return 0;
        }
        return value instanceof Collection<?> collection ? collection.size() : 1;
    }

    private static long elapsed(long started) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
    }

    private enum Operation {
        SAVE, FIND_BY_ID, FIND_ALL, EXISTS_BY_ID, FIND_BY_EMAIL,
        EXISTS_BY_EMAIL, FIND_BY_STATUS, FIND_DUE_FOR_DELETION, DELETE_BY_ID, FIND_PAGE, FIND_DUE_BATCH, PURGE
    }
}
