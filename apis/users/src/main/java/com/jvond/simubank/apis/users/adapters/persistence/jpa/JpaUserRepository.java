package com.jvond.simubank.apis.users.adapters.persistence.jpa;

import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JpaUserRepository extends JpaRepository<UserJpaEntity, UUID> {
    @Transactional(readOnly = true)
    Optional<UserJpaEntity> findByEmail(String email);

    @Transactional(readOnly = true)
    boolean existsByEmail(String email);

    @Transactional(readOnly = true)
    List<UserJpaEntity> findByStatus(UserStatus status);

    @Transactional(readOnly = true)
    List<UserJpaEntity> findByStatusAndDeletionScheduledAtLessThanEqual(UserStatus status, Instant cutoff);
}
