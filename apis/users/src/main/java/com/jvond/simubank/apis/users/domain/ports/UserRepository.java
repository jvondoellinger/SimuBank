package com.jvond.simubank.apis.users.domain.ports;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.exceptions.ImmediateUserDeletionException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.repositories.BaseRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

/**
 * User persistence port. Email lookups use the canonical Email value.
 * Missing results complete empty; existence checks emit false.
 * Adapters must enforce unique canonical emails and preserve the deletion guard.
 * Read/write failures follow the shared repository exception contracts.
 */
public interface UserRepository extends BaseRepository<User, UUID> {

    Mono<User> findByEmail(Email email);

    Mono<Boolean> existsByEmail(Email email);

    Flux<User> findByStatus(UserStatus status);

    /** Returns only scheduled users whose deletion date is at or before the cutoff. */
    Flux<User> findDueForDeletion(Instant cutoff);

    /**
     * Direct deletion is forbidden, even through a BaseRepository reference.
     * Use User.scheduleDeletion or User.deactivate and persist with save instead.
     * Adapters must not replace this behavior with physical deletion.
     */
    @Override
    default Mono<Void> deleteById(UUID id) {
        return Mono.error(new ImmediateUserDeletionException());
    }
}
