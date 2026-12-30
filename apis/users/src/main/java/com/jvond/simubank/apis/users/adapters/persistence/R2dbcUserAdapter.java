package com.jvond.simubank.apis.users.adapters.persistence;

import com.jvond.simubank.apis.users.adapters.persistence.r2dbc.R2dbcUserRepository;
import com.jvond.simubank.apis.users.adapters.persistence.r2dbc.UserR2dbcMapper;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.exceptions.ImmediateUserDeletionException;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.apis.users.domain.ports.UserDeletionRepository;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

@Repository
public class R2dbcUserAdapter implements UserRepository, UserDeletionRepository {
    private static final Logger LOG = LoggerFactory.getLogger(R2dbcUserAdapter.class);
    private final R2dbcUserRepository repository;

    public R2dbcUserAdapter(R2dbcUserRepository repository) {
        this.repository = repository;
    }

    @Override
    public Mono<User> save(User user) {
        return PersistenceOperations.mono(LOG, PersistenceOperation.SAVE,
            () -> repository.save(UserR2dbcMapper.toEntity(user)).map(UserR2dbcMapper::toDomain));
    }

    @Override
    public Mono<User> findById(UUID id) {
        return PersistenceOperations.mono(LOG, PersistenceOperation.FIND_BY_ID,
            () -> repository.findById(Objects.requireNonNull(id)).map(UserR2dbcMapper::toDomain));
    }

    @Override
    public Flux<User> findAll() {
        return PersistenceOperations.flux(LOG, PersistenceOperation.FIND_ALL,
            () -> repository.findAll().map(UserR2dbcMapper::toDomain));
    }

    @Override
    public Mono<Boolean> existsById(UUID id) {
        return PersistenceOperations.mono(LOG, PersistenceOperation.EXISTS_BY_ID,
            () -> repository.existsById(Objects.requireNonNull(id)));
    }

    @Override
    public Mono<User> findByEmail(Email email) {
        return PersistenceOperations.mono(LOG, PersistenceOperation.FIND_BY_EMAIL,
            () -> repository.findByEmail(email.value()).map(UserR2dbcMapper::toDomain));
    }

    @Override
    public Mono<Boolean> existsByEmail(Email email) {
        return PersistenceOperations.mono(LOG, PersistenceOperation.EXISTS_BY_EMAIL,
            () -> repository.existsByEmail(email.value()));
    }

    @Override
    public Flux<User> findByStatus(UserStatus status) {
        return PersistenceOperations.flux(LOG, PersistenceOperation.FIND_BY_STATUS,
            () -> repository.findByStatus(Objects.requireNonNull(status)).map(UserR2dbcMapper::toDomain));
    }

    @Override
    public Flux<User> findPage(UserStatus status, int page, int size) {
        return PersistenceOperations.flux(LOG, PersistenceOperation.FIND_PAGE, () -> {
            if (page < 0 || size < 1 || size > 100) {
                throw new IllegalArgumentException("Invalid page bounds.");
            }
            long offset = (long) page * size;
            return (status == null
                ? repository.findPage(size, offset)
                : repository.findPageByStatus(status.name(), size, offset)).map(UserR2dbcMapper::toDomain);
        });
    }

    @Override
    public Flux<User> findDueForDeletion(int limit) {
        return PersistenceOperations.flux(LOG, PersistenceOperation.FIND_DUE_BATCH, () -> {
            if (limit < 1 || limit > 500) {
                throw new IllegalArgumentException("Invalid deletion batch size.");
            }
            return repository.findDueBatch(now(), limit).map(UserR2dbcMapper::toDomain);
        });
    }

    @Override
    public Flux<User> findDueForDeletion(Instant cutoff) {
        return PersistenceOperations.flux(LOG, PersistenceOperation.FIND_DUE_FOR_DELETION,
            () -> repository
                .findByStatusAndDeletionScheduledAtLessThanEqual(UserStatus.DELETION_SCHEDULED,
                    Objects.requireNonNull(cutoff).truncatedTo(ChronoUnit.MICROS))
                .map(UserR2dbcMapper::toDomain));
    }

    @Override
    public Mono<Boolean> deleteIfDue(User candidate) {
        return PersistenceOperations
            .mono(LOG, PersistenceOperation.PURGE,
                () -> candidate.isDeletionDue()
                    ? repository
                        .deleteIfDue(candidate.getId(), Objects.requireNonNull(candidate.snapshot().version()),
                            now())
                        .map(deleted -> deleted == 1)
                    : Mono.just(false));
    }

    @Override
    public Mono<Void> deleteById(UUID id) {
        return PersistenceOperations.mono(LOG, PersistenceOperation.DELETE_BY_ID,
            () -> Mono.error(new ImmediateUserDeletionException()));
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
