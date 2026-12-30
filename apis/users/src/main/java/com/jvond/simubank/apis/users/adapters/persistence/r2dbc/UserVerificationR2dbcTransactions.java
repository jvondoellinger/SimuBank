package com.jvond.simubank.apis.users.adapters.persistence.r2dbc;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.entities.EmailVerification;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import java.util.Objects;

@Component
public class UserVerificationR2dbcTransactions {
    private final R2dbcUserRepository users;
    private final R2dbcEmailVerificationRepository verifications;
    private final TransactionalOperator transactions;

    public UserVerificationR2dbcTransactions(
        R2dbcUserRepository users,
        R2dbcEmailVerificationRepository verifications,
        TransactionalOperator transactions) {
        this.users = users;
        this.verifications = verifications;
        this.transactions = transactions;
    }

    public Mono<EmailVerification> save(User user, EmailVerification verification) {
        return Mono.defer(() -> {
            requireMatchingUser(user, verification);
            return users.lockById(user.getId())
                .switchIfEmpty(Mono.error(new OptimisticLockingFailureException("User no longer exists.")))
                .flatMap(current -> {
                    if (!Objects.equals(current.version, user.snapshot().version())) {
                        return Mono.error(new OptimisticLockingFailureException("User version has changed."));
                    }
                    return verifications.save(EmailVerificationR2dbcMapper.toEntity(verification));
                })
                .map(EmailVerificationR2dbcMapper::toDomain);
        }).as(transactions::transactional);
    }

    public Mono<User> complete(User user, EmailVerification verification) {
        return Mono.defer(() -> {
            requireMatchingUser(user, verification);
            if (verification.snapshot().consumedAt() == null) {
                return Mono
                    .error(new IllegalArgumentException("Verification must be consumed before activation."));
            }
            return users.save(UserR2dbcMapper.toEntity(user))
                .flatMap(saved -> verifications.save(EmailVerificationR2dbcMapper.toEntity(verification))
                    .thenReturn(UserR2dbcMapper.toDomain(saved)));
        }).as(transactions::transactional);
    }

    private void requireMatchingUser(User user, EmailVerification verification) {
        if (!user.getId().equals(verification.snapshot().userId())
            || !user.getEmail().equals(verification.snapshot().email())) {
            throw new IllegalArgumentException("Verification must belong to the current user and email.");
        }
    }
}
