package com.jvond.simubank.apis.users.adapters.persistence.jpa;

import com.jvond.simubank.apis.users.adapters.persistence.JpaUserAdapter;
import com.jvond.simubank.apis.users.configs.UsersPersistenceConfiguration;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.aggregates.UserState;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.exceptions.ImmediateUserDeletionException;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.exceptions.RepositoryWriteException;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.testcontainers.mysql.MySQLContainer;
import reactor.test.StepVerifier;

import javax.sql.DataSource;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UserJpaMySqlIT {
    private static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4")
            .withDatabaseName("simubank_test");
    private static AnnotationConfigApplicationContext context;
    private static UserRepository users;
    private static JpaUserRepository jpa;

    @BeforeAll
    static void startMySql() {
        MYSQL.start();
        context = new AnnotationConfigApplicationContext(DatabaseConfiguration.class);
        users = context.getBean(UserRepository.class);
        jpa = context.getBean(JpaUserRepository.class);
    }

    @BeforeEach
    void resetDatabase() {
        // Test-only fixture cleanup bypasses the user-facing deletion contract.
        jpa.deleteAllInBatch();
    }

    @AfterAll
    static void stopMySql() {
        if (context != null) {
            context.close();
        }
        MYSQL.stop();
    }

    @Test
    void migrationsJpaValidationAndCanonicalEmailQueriesWorkOnMySql() {
        User original = user("  USER@Example.com ");
        User saved = users.save(original).block();
        assertNotNull(saved);
        assertNotNull(saved.snapshot().version());

        StepVerifier.create(users.findById(saved.getId()))
                .assertNext(found -> assertEquals("user@example.com", found.getEmail().value())).verifyComplete();
        StepVerifier.create(users.findByEmail(new Email("USER@EXAMPLE.COM")))
                .assertNext(found -> assertEquals(saved.getId(), found.getId())).verifyComplete();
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
        StepVerifier.create(users.existsByEmail(new Email("missing@example.com"))).expectNext(false).verifyComplete();
        StepVerifier.create(users.findAll()).verifyComplete();
        StepVerifier.create(users.findByStatus(UserStatus.ACTIVE)).verifyComplete();
        StepVerifier.create(users.findDueForDeletion(Instant.now())).verifyComplete();
    }

    @Test
    void uniqueEmailConstraintRejectsDuplicatesAtomically() {
        users.save(user("user@example.com")).block();

        StepVerifier.create(users.save(user("USER@EXAMPLE.COM")))
                .expectErrorSatisfies(error -> {
                    assertInstanceOf(RepositoryWriteException.class, error);
                    assertNotNull(error.getCause());
                }).verify();
        assertEquals(1, jpa.count());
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
                UserStatus.DELETION_SCHEDULED, requested.minusSeconds(1), requested, null,
                requested, now, null, UserStatus.PENDING, null, null, null));
        User future = user("future@example.com");
        future.scheduleDeletion();
        users.save(due).block();
        users.save(future).block();
        users.save(user("pending@example.com")).block();

        StepVerifier.create(users.findDueForDeletion(now))
                .assertNext(found -> assertEquals(due.getId(), found.getId())).verifyComplete();
    }

    @Test
    void existingUsersCannotBeDeletedThroughTheAdapter() {
        User saved = users.save(user("user@example.com")).block();
        StepVerifier.create(users.deleteById(saved.getId()))
                .expectError(ImmediateUserDeletionException.class).verify();
        assertTrue(jpa.existsById(saved.getId()));
    }

    @Test
    void staleVerificationCannotCommitActivationAndRollbackPreservesPendingStatus() {
        var port=context.getBean(com.jvond.simubank.apis.users.domain.ports.EmailVerificationRepository.class);
        User saved=users.save(user("verify@example.com")).block();
        var verification=port.save(saved,com.jvond.simubank.apis.users.domain.entities.EmailVerification.issue(
            saved.getId(),saved.getEmail(),"a".repeat(64))).block();
        var stale=port.findByUserId(saved.getId()).block();
        assertFalse(verification.verify(saved.getEmail(),"b".repeat(64)));
        port.save(saved,verification).block();
        assertTrue(stale.verify(saved.getEmail(),"a".repeat(64)));
        saved.activate();
        StepVerifier.create(port.complete(saved,stale)).expectError(RepositoryWriteException.class).verify();
        assertEquals(UserStatus.PENDING,users.findById(saved.getId()).block().getStatus());
        assertNull(port.findByUserId(saved.getId()).block().snapshot().consumedAt());
    }

    @Test
    void concurrentPurgeAttemptsDeleteOnlyOnce() {
        var port=context.getBean(com.jvond.simubank.apis.users.domain.ports.UserDeletionRepository.class);
        Instant due=Instant.now().minusSeconds(1);Instant requested=due.minus(User.DELETION_DELAY);
        User saved=users.save(User.restore(new UserState(UUID.randomUUID(),new Email("purge@example.com"),"Purge",
            UserStatus.DELETION_SCHEDULED,requested.minusSeconds(1),requested,null,requested,due,null,UserStatus.PENDING,null, null, null))).block();
        var results=reactor.core.publisher.Mono.zip(port.deleteIfDue(saved),port.deleteIfDue(saved)).block();
        assertNotEquals(results.getT1(),results.getT2());
        assertFalse(users.existsById(saved.getId()).block());
    }

    @Test
    void passwordHashesRoundTripAndStaleChangesCannotReplaceTheWinningCredential() {
        var original=user("password@example.invalid");
        original.createPassword(new com.jvond.simubank.apis.users.domain.valueobjects.PasswordHash("initial-test-hash"));
        var saved=users.save(original).block();
        assertEquals("initial-test-hash",saved.getPasswordHash().orElseThrow().value());
        assertEquals(0,saved.getPasswordUpdatedAt().orElseThrow().getNano()%1000);
        var first=users.findById(saved.getId()).block();var stale=users.findById(saved.getId()).block();
        first.changePassword(new com.jvond.simubank.apis.users.domain.valueobjects.PasswordHash("winning-test-hash"));users.save(first).block();
        stale.changePassword(new com.jvond.simubank.apis.users.domain.valueobjects.PasswordHash("stale-test-hash"));
        StepVerifier.create(users.save(stale)).expectError(RepositoryWriteException.class).verify();
        assertEquals("winning-test-hash",users.findById(saved.getId()).block().getPasswordHash().orElseThrow().value());
    }

    private static User user(String email) {
        return User.register(UUID.randomUUID(), new Email(email), "Test User");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = JpaUserRepository.class)
    @Import({UsersPersistenceConfiguration.class, JpaUserAdapter.class, UserVerificationJpaTransactions.class, com.jvond.simubank.apis.users.adapters.persistence.JpaEmailVerificationAdapter.class})
    static class DatabaseConfiguration {
        @Bean(destroyMethod = "close")
        HikariDataSource dataSource() {
            HikariConfig config = new HikariConfig();
            config.setJdbcUrl(MYSQL.getJdbcUrl());
            config.addDataSourceProperty("connectionTimeZone", "UTC");
            config.addDataSourceProperty("forceConnectionTimeZoneToSession", "true");
            config.setUsername(MYSQL.getUsername());
            config.setPassword(MYSQL.getPassword());
            config.setMaximumPoolSize(4);
            return new HikariDataSource(config);
        }

        @Bean
        LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
            Flyway.configure().dataSource(dataSource).locations("classpath:db/migration/users").load().migrate();
            LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(dataSource);
            factory.setPackagesToScan(UserJpaEntity.class.getPackageName());
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            Properties properties = new Properties();
            properties.setProperty("hibernate.hbm2ddl.auto", "validate");
            properties.setProperty("hibernate.jdbc.time_zone", "UTC");
            factory.setJpaProperties(properties);
            return factory;
        }

        @Bean
        PlatformTransactionManager transactionManager(EntityManagerFactory factory) {
            return new JpaTransactionManager(factory);
        }
    }
}
