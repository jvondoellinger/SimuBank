package com.jvond.simubank.apis.users.adapters.persistence.r2dbc;

import com.jvond.simubank.apis.users.adapters.persistence.R2dbcUserAdapter;
import com.jvond.simubank.apis.users.configs.UsersPersistenceConfiguration;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.aggregates.UserState;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.exceptions.ImmediateUserDeletionException;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.exceptions.RepositoryWriteException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.data.r2dbc.repository.config.EnableR2dbcRepositories;
import org.springframework.data.r2dbc.config.AbstractR2dbcConfiguration;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.transaction.ReactiveTransactionManager;
import io.r2dbc.spi.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UserR2dbcPostgresIT {
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17")
        .withDatabaseName("simubank_test");
    private static AnnotationConfigApplicationContext context;
    private static UserRepository users;
    private static R2dbcUserRepository r2dbc;

    @BeforeAll
    static void startPostgres() {
        POSTGRES.start();
        context = new AnnotationConfigApplicationContext(DatabaseConfiguration.class);
        users = context.getBean(UserRepository.class);
        r2dbc = context.getBean(R2dbcUserRepository.class);
    }

    @BeforeEach
    void resetDatabase() {
        // en-US: Test fixture cleanup bypasses the public deletion contract.
        // pt-BR: A limpeza dos testes ignora o contrato público de exclusão.
        r2dbc.deleteAll().block();
    }

    @AfterAll
    static void stopPostgres() {
        if (context != null) {
            context.close();
        }
        POSTGRES.stop();
    }

    @Test
    void migrationsAndCanonicalEmailQueriesWorkOnPostgres() {
        User original = user("  USER@Example.com ");
        User saved = users.save(original).block();
        assertNotNull(saved);
        assertNotNull(saved.snapshot().version());

        StepVerifier.create(users.findById(saved.getId()))
            .assertNext(found -> assertEquals("user@example.com", found.getEmail().value()))
            .verifyComplete();
        StepVerifier.create(users.findByEmail(new Email("USER@EXAMPLE.COM")))
            .assertNext(found -> assertEquals(saved.getId(), found.getId()))
            .verifyComplete();
        StepVerifier.create(users.existsById(saved.getId())).expectNext(true).verifyComplete();
        StepVerifier.create(users.existsByEmail(new Email("user@example.com"))).expectNext(true).verifyComplete();
        StepVerifier.create(users.findAll()).expectNextCount(1).verifyComplete();
        StepVerifier.create(users.findByStatus(UserStatus.PENDING)).expectNextCount(1).verifyComplete();
    }

    @Test
    void missingUsersAndEmptyCollectionsCompleteNormally() {
        StepVerifier.create(users.findById(UUID.randomUUID())).verifyComplete();
        StepVerifier.create(users.findByEmail(new Email("missing@example.com"))).verifyComplete();
        StepVerifier.create(users.existsById(UUID.randomUUID())).expectNext(false).verifyComplete();
        StepVerifier.create(users.existsByEmail(new Email("missing@example.com")))
            .expectNext(false)
            .verifyComplete();
        StepVerifier.create(users.findAll()).verifyComplete();
        StepVerifier.create(users.findByStatus(UserStatus.ACTIVE)).verifyComplete();
        StepVerifier.create(users.findDueForDeletion(Instant.now())).verifyComplete();
    }

    @Test
    void uniqueEmailConstraintRejectsDuplicatesAtomically() {
        users.save(user("user@example.com")).block();

        StepVerifier.create(users.save(user("USER@EXAMPLE.COM"))).expectErrorSatisfies(error -> {
            assertInstanceOf(RepositoryWriteException.class, error);
            assertNotNull(error.getCause());
        }).verify();
        assertEquals(1, r2dbc.count().block());
    }

    @Test
    void staleUpdatesCannotUndoAnotherSavedLifecycleChange() {
        User saved = users.save(user("user@example.com")).block();
        User first = users.findById(saved.getId()).block();
        User stale = users.findById(saved.getId()).block();
        first.block();
        users.save(first).block();
        stale.activate();

        StepVerifier.create(users.save(stale)).expectError(RepositoryWriteException.class).verify();
        assertEquals(UserStatus.BLOCKED, users.findById(saved.getId()).block().getStatus());
    }

    @Test
    void saveAndReloadPreserveHistoryForCancellationAndUnblocking() {
        User user = user("user@example.com");
        user.block();
        user.scheduleDeletion();
        User saved = users.save(user).block();
        User restored = users.findById(saved.getId()).block();
        Instant dueAt = restored.getDeletionScheduledAt().orElseThrow();

        StepVerifier.create(users.findDueForDeletion(dueAt.minusNanos(1))).verifyComplete();
        StepVerifier.create(users.findDueForDeletion(dueAt)).expectNextCount(1).verifyComplete();
        StepVerifier.create(users.findByStatus(UserStatus.DELETION_SCHEDULED)).expectNextCount(1).verifyComplete();
        assertFalse(restored.canAccess());
        restored.cancelDeletion();
        User blocked = users.save(restored).block();
        assertEquals(UserStatus.BLOCKED, blocked.getStatus());
        blocked.unblock();
        assertEquals(UserStatus.PENDING, users.save(blocked).block().getStatus());
        StepVerifier.create(users.findDueForDeletion(dueAt.plusSeconds(1))).verifyComplete();
    }

    @Test
    void dueQueryRequiresBothScheduledStatusAndElapsedDeadline() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        Instant requested = now.minus(User.DELETION_DELAY);
        User due = User.restore(new UserState(UUID.randomUUID(), new Email("due@example.com"), "Due User",
            UserStatus.DELETION_SCHEDULED, requested.minusSeconds(1), requested, null, requested, now, null,
            UserStatus.PENDING, null, null, null));
        User future = user("future@example.com");
        future.scheduleDeletion();
        users.save(due).block();
        users.save(future).block();
        users.save(user("pending@example.com")).block();

        StepVerifier.create(users.findDueForDeletion(now))
            .assertNext(found -> assertEquals(due.getId(), found.getId()))
            .verifyComplete();
    }

    @Test
    void existingUsersCannotBeDeletedThroughTheAdapter() {
        User saved = users.save(user("user@example.com")).block();
        StepVerifier.create(users.deleteById(saved.getId()))
            .expectError(ImmediateUserDeletionException.class)
            .verify();
        assertTrue(r2dbc.existsById(saved.getId()).block());
    }

    @Test
    void staleVerificationCannotCommitActivationAndRollbackPreservesPendingStatus() {
        var port = context.getBean(com.jvond.simubank.apis.users.domain.ports.EmailVerificationRepository.class);
        User saved = users.save(user("verify@example.com")).block();
        var verification = port
            .save(saved,
                com.jvond.simubank.apis.users.domain.entities.EmailVerification.issue(saved.getId(),
                    saved.getEmail(), "a".repeat(64)))
            .block();
        var stale = port.findByUserId(saved.getId()).block();
        assertFalse(verification.verify(saved.getEmail(), "b".repeat(64)));
        port.save(saved, verification).block();
        assertTrue(stale.verify(saved.getEmail(), "a".repeat(64)));
        saved.activate();
        StepVerifier.create(port.complete(saved, stale)).expectError(RepositoryWriteException.class).verify();
        assertEquals(UserStatus.PENDING, users.findById(saved.getId()).block().getStatus());
        assertNull(port.findByUserId(saved.getId()).block().snapshot().consumedAt());
    }

    @Test
    void concurrentPurgeAttemptsDeleteOnlyOnce() {
        var port = context.getBean(com.jvond.simubank.apis.users.domain.ports.UserDeletionRepository.class);
        Instant due = Instant.now().minusSeconds(1);
        Instant requested = due.minus(User.DELETION_DELAY);
        User saved = users.save(User.restore(new UserState(UUID.randomUUID(), new Email("purge@example.com"),
            "Purge", UserStatus.DELETION_SCHEDULED, requested.minusSeconds(1), requested, null, requested, due,
            null, UserStatus.PENDING, null, null, null))).block();
        var results = reactor.core.publisher.Mono.zip(port.deleteIfDue(saved), port.deleteIfDue(saved)).block();
        assertNotEquals(results.getT1(), results.getT2());
        assertFalse(users.existsById(saved.getId()).block());
    }

    @Test
    void passwordHashesRoundTripAndStaleChangesCannotReplaceTheWinningCredential() {
        var original = user("password@example.invalid");
        original.createPassword(
            new com.jvond.simubank.apis.users.domain.valueobjects.PasswordHash("initial-test-hash"));
        var saved = users.save(original).block();
        assertEquals("initial-test-hash", saved.getPasswordHash().orElseThrow().value());
        assertEquals(0, saved.getPasswordUpdatedAt().orElseThrow().getNano() % 1000);
        var first = users.findById(saved.getId()).block();
        var stale = users.findById(saved.getId()).block();
        first.changePassword(
            new com.jvond.simubank.apis.users.domain.valueobjects.PasswordHash("winning-test-hash"));
        users.save(first).block();
        stale
            .changePassword(new com.jvond.simubank.apis.users.domain.valueobjects.PasswordHash("stale-test-hash"));
        StepVerifier.create(users.save(stale)).expectError(RepositoryWriteException.class).verify();
        assertEquals("winning-test-hash",
            users.findById(saved.getId()).block().getPasswordHash().orElseThrow().value());
    }

    @Test
    void challengeCannotBeSavedAfterTheUserEmailHasChanged() {
        var port = context.getBean(com.jvond.simubank.apis.users.domain.ports.EmailVerificationRepository.class);
        var saved = users.save(user("before@example.invalid")).block();
        var stale = users.findById(saved.getId()).block();
        saved.updateEmail(new Email("after@example.invalid"));
        users.save(saved).block();
        var challenge = com.jvond.simubank.apis.users.domain.entities.EmailVerification.issue(stale.getId(),
            stale.getEmail(), "a".repeat(64));
        StepVerifier.create(port.save(stale, challenge)).expectError(RepositoryWriteException.class).verify();
        assertNull(port.findByUserId(saved.getId()).block());
        assertEquals("after@example.invalid", users.findById(saved.getId()).block().getEmail().value());
    }

    @Test
    void concurrentConfirmationsHaveOneWinnerAndConsumeTheChallengeAtomically() {
        var port = context.getBean(com.jvond.simubank.apis.users.domain.ports.EmailVerificationRepository.class);
        var saved = users.save(user("concurrent-verification@example.invalid")).block();
        port.save(saved, com.jvond.simubank.apis.users.domain.entities.EmailVerification.issue(saved.getId(),
            saved.getEmail(), "a".repeat(64))).block();
        var first = users.findById(saved.getId()).block();
        var second = users.findById(saved.getId()).block();
        var firstCode = port.findByUserId(saved.getId()).block();
        var secondCode = port.findByUserId(saved.getId()).block();
        assertTrue(firstCode.verify(first.getEmail(), "a".repeat(64)));
        assertTrue(secondCode.verify(second.getEmail(), "a".repeat(64)));
        first.activate();
        second.activate();
        var results = reactor.core.publisher.Mono
            .zip(port.complete(first, firstCode).materialize(), port.complete(second, secondCode).materialize())
            .block();
        assertNotEquals(results.getT1().isOnNext(), results.getT2().isOnNext());
        var failure = results.getT1().isOnError()
            ? results.getT1().getThrowable()
            : results.getT2().getThrowable();
        assertInstanceOf(RepositoryWriteException.class, failure);
        assertEquals(UserStatus.ACTIVE, users.findById(saved.getId()).block().getStatus());
        assertNotNull(port.findByUserId(saved.getId()).block().snapshot().consumedAt());
    }

    @Test
    void nativeUuidTimeZoneAndPrivateSchemaAreUsedWithoutPublicTables() {
        var database = context.getBean(org.springframework.r2dbc.core.DatabaseClient.class);
        var tables = database
            .sql("SELECT count(*) AS total FROM information_schema.tables "
                + "WHERE table_schema='public' AND table_name IN ('users','user_email_verifications')")
            .map((row, metadata) -> row.get("total", Long.class))
            .one()
            .block();
        assertEquals(0L, tables);
        var type = database
            .sql("SELECT data_type FROM information_schema.columns "
                + "WHERE table_schema='simubank' AND table_name='users' AND column_name='id'")
            .map((row, metadata) -> row.get("data_type", String.class))
            .one()
            .block();
        assertEquals("uuid", type);
        var timestamp = Instant.parse("2026-01-01T00:00:00.123456Z");
        var original = User.restore(new UserState(UUID.randomUUID(), new Email("timezone@example.invalid"), "Time",
            UserStatus.PENDING, timestamp, timestamp, null, null, null, null, null, null, null, null));
        var saved = users.save(original).block();
        assertEquals(timestamp, users.findById(saved.getId()).block().getCreatedAt());
    }

    private static User user(String email) {
        return User.register(UUID.randomUUID(), new Email(email), "Test User");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableR2dbcRepositories(basePackageClasses = R2dbcUserRepository.class)
    @Import({UsersPersistenceConfiguration.class, R2dbcUserAdapter.class, UserVerificationR2dbcTransactions.class,
            com.jvond.simubank.apis.users.adapters.persistence.R2dbcEmailVerificationAdapter.class})
    static class DatabaseConfiguration extends AbstractR2dbcConfiguration {
        @Bean
        @Override
        public ConnectionFactory connectionFactory() {
            Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration/postgresql/users")
                .schemas("simubank")
                .defaultSchema("simubank")
                .load()
                .migrate();
            return ConnectionFactories.get(ConnectionFactoryOptions.builder()
                .option(ConnectionFactoryOptions.DRIVER, "postgresql")
                .option(ConnectionFactoryOptions.HOST, POSTGRES.getHost())
                .option(ConnectionFactoryOptions.PORT, POSTGRES.getMappedPort(5432))
                .option(ConnectionFactoryOptions.DATABASE, POSTGRES.getDatabaseName())
                .option(ConnectionFactoryOptions.USER, POSTGRES.getUsername())
                .option(ConnectionFactoryOptions.PASSWORD, POSTGRES.getPassword())
                .build());
        }

        @Bean
        ReactiveTransactionManager transactionManager(ConnectionFactory factory) {
            return new R2dbcTransactionManager(factory);
        }
    }
}
