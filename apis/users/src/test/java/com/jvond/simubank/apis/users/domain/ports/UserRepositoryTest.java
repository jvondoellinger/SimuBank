package com.jvond.simubank.apis.users.domain.ports;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.exceptions.ImmediateUserDeletionException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.repositories.BaseRepository;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.UUID;

class UserRepositoryTest {

    @Test
    void inheritedDeleteIsRejectedReactivelyEvenThroughTheSharedContract() {
        BaseRepository<User, UUID> repository = new UnimplementedUserRepository();

        StepVerifier.create(repository.deleteById(UUID.randomUUID()))
            .expectError(ImmediateUserDeletionException.class)
            .verify();
    }

    /**
     * <p><strong>en-US:</strong> Any unexpected persistence access fails the deletion safety test.</p>
     *
     * <p><strong>pt-BR:</strong> Qualquer acesso inesperado à persistência faz o teste de proteção de
     *     exclusão falhar.</p>
     */
    private static final class UnimplementedUserRepository implements UserRepository {
        @Override
        public Mono<User> save(User user) {
            throw new AssertionError("Unexpected save");
        }

        @Override
        public Mono<User> findById(UUID id) {
            throw new AssertionError("Unexpected read");
        }

        @Override
        public Flux<User> findAll() {
            throw new AssertionError("Unexpected read");
        }

        @Override
        public Mono<Boolean> existsById(UUID id) {
            throw new AssertionError("Unexpected read");
        }

        @Override
        public Mono<User> findByEmail(Email email) {
            throw new AssertionError("Unexpected read");
        }

        @Override
        public Mono<Boolean> existsByEmail(Email email) {
            throw new AssertionError("Unexpected read");
        }

        @Override
        public Flux<User> findByStatus(UserStatus status) {
            throw new AssertionError("Unexpected read");
        }

        @Override
        public Flux<User> findPage(UserStatus status, int page, int size) {
            throw new AssertionError("Unexpected read");
        }

        @Override
        public Flux<User> findDueForDeletion(Instant cutoff) {
            throw new AssertionError("Unexpected read");
        }
    }
}
