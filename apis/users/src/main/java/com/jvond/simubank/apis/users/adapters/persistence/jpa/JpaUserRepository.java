package com.jvond.simubank.apis.users.adapters.persistence.jpa;

import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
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
    List<UserJpaEntity> findByStatus(UserStatus status, Pageable page);

    @Transactional(readOnly = true)
    List<UserJpaEntity> findByStatusAndDeletionScheduledAtLessThanEqual(UserStatus status, Instant cutoff, Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserJpaEntity u where u.id = :id")
    Optional<UserJpaEntity> lockById(@Param("id") UUID id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("delete from UserJpaEntity u where u.id = :id and u.version = :version "
            + "and u.status = :status and u.deletionScheduledAt <= :cutoff")
    int deleteIfDue(@Param("id") UUID id, @Param("version") Long version,
                    @Param("status") UserStatus status, @Param("cutoff") Instant cutoff);

    @Transactional(readOnly = true)
    List<UserJpaEntity> findByStatusAndDeletionScheduledAtLessThanEqual(UserStatus status, Instant cutoff);
}
