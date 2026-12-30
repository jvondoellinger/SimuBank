package com.jvond.simubank.apis.users.adapters.persistence;

import com.jvond.simubank.apis.users.adapters.persistence.r2dbc.*;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.entities.EmailVerification;
import com.jvond.simubank.apis.users.domain.ports.EmailVerificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;
import java.util.UUID;

@Repository
public class R2dbcEmailVerificationAdapter implements EmailVerificationRepository {
    private static final Logger LOG = LoggerFactory.getLogger(R2dbcEmailVerificationAdapter.class);
    private final R2dbcEmailVerificationRepository repository;
    private final UserVerificationR2dbcTransactions transactions;

    public R2dbcEmailVerificationAdapter(
        R2dbcEmailVerificationRepository repository,
        UserVerificationR2dbcTransactions transactions) {
        this.repository = repository;
        this.transactions = transactions;
    }

    @Override
    public Mono<EmailVerification> findByUserId(UUID id) {
        return PersistenceOperations.mono(LOG, PersistenceOperation.VERIFICATION_READ,
            () -> repository.findById(id).map(EmailVerificationR2dbcMapper::toDomain));
    }

    @Override
    public Mono<EmailVerification> save(User user, EmailVerification verification) {
        return PersistenceOperations.mono(LOG, PersistenceOperation.VERIFICATION_SAVE,
            () -> transactions.save(user, verification));
    }

    @Override
    public Mono<User> complete(User user, EmailVerification verification) {
        return PersistenceOperations.mono(LOG, PersistenceOperation.VERIFICATION_COMPLETE,
            () -> transactions.complete(user, verification));
    }
}
