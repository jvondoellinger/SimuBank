package com.jvond.simubank.apis.users.adapters.persistence;

import com.jvond.simubank.apis.users.adapters.persistence.r2dbc.*;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.entities.PasswordRecovery;
import com.jvond.simubank.apis.users.domain.ports.DeletionCancellationRepository;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import java.util.Optional;
import java.util.function.BiFunction;

@Repository
public class R2dbcDeletionCancellationAdapter implements DeletionCancellationRepository {
    private static final Logger LOG = LoggerFactory.getLogger(R2dbcDeletionCancellationAdapter.class);
    private final R2dbcUserRepository users;
    private final R2dbcDeletionCancellationRepository recoveries;
    private final TransactionalOperator transactions;

    public R2dbcDeletionCancellationAdapter(R2dbcUserRepository users, R2dbcDeletionCancellationRepository recoveries,
                                        TransactionalOperator transactions) {
        this.users = users;
        this.recoveries = recoveries;
        this.transactions = transactions;
    }

    @Override
    public <T> Mono<T> withLockedAccount(Email email, BiFunction<User, Optional<PasswordRecovery>, Mono<T>> operation) {
        return PersistenceOperations.mono(LOG, PersistenceOperation.RECOVERY_ACCOUNT_LOCK,
                        () -> users.lockByEmail(email.value()).map(UserR2dbcMapper::toDomain))
                .flatMap(user -> PersistenceOperations.mono(LOG, PersistenceOperation.RECOVERY_READ,
                                () -> recoveries.findById(user.getId()).map(DeletionCancellationR2dbcMapper::toDomain))
                        .map(Optional::of).defaultIfEmpty(Optional.empty())
                        .flatMap(recovery -> operation.apply(user, recovery)))
                .as(transactions::transactional);
    }

    @Override
    public Mono<PasswordRecovery> save(PasswordRecovery recovery) {
        return PersistenceOperations.mono(LOG, PersistenceOperation.RECOVERY_SAVE,
                () -> recoveries.save(DeletionCancellationR2dbcMapper.toEntity(recovery))
                        .map(DeletionCancellationR2dbcMapper::toDomain));
    }

    @Override
    public Mono<User> complete(User user, PasswordRecovery recovery) {
        return PersistenceOperations.mono(LOG, PersistenceOperation.RECOVERY_COMPLETE,
                () -> users.save(UserR2dbcMapper.toEntity(user))
                        .flatMap(saved -> recoveries.save(DeletionCancellationR2dbcMapper.toEntity(recovery))
                                .thenReturn(UserR2dbcMapper.toDomain(saved))));
    }
}
