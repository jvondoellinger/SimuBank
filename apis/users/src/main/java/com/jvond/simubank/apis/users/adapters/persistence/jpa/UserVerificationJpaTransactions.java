package com.jvond.simubank.apis.users.adapters.persistence.jpa;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.entities.EmailVerification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.Objects;

@Component
public class UserVerificationJpaTransactions {
    private final JpaUserRepository users;
    private final JpaEmailVerificationRepository verifications;
    public UserVerificationJpaTransactions(JpaUserRepository users, JpaEmailVerificationRepository verifications) {
        this.users = users; this.verifications = verifications;
    }

    @Transactional
    public EmailVerification save(User user, EmailVerification verification) {
        requireMatchingUser(user, verification);
        var current = users.lockById(user.getId()).orElseThrow(() -> stale(user));
        if (!Objects.equals(current.version, user.snapshot().version())) { throw stale(user); }
        return EmailVerificationJpaMapper.toDomain(verifications.saveAndFlush(EmailVerificationJpaMapper.toEntity(verification)));
    }

    @Transactional
    public User complete(User user, EmailVerification verification) {
        requireMatchingUser(user, verification);
        if (verification.snapshot().consumedAt() == null) { throw new IllegalArgumentException("Verification must be consumed before activation."); }
        var saved = users.saveAndFlush(UserJpaMapper.toEntity(user));
        verifications.saveAndFlush(EmailVerificationJpaMapper.toEntity(verification));
        return UserJpaMapper.toDomain(saved);
    }

    private void requireMatchingUser(User user, EmailVerification verification) {
        if (!user.getId().equals(verification.snapshot().userId()) || !user.getEmail().equals(verification.snapshot().email())) {
            throw new IllegalArgumentException("Verification must belong to the current user and email.");
        }
    }

    private ObjectOptimisticLockingFailureException stale(User user) {
        return new ObjectOptimisticLockingFailureException(UserJpaEntity.class, user.getId());
    }
}
