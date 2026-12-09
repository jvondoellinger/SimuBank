package com.jvond.simubank.apis.users.adapters.persistence.jpa;

import com.jvond.simubank.apis.users.adapters.persistence.JpaUserAdapter;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.exceptions.ImmediateUserDeletionException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.exceptions.RepositoryReadException;
import com.jvond.simubank.shared.exceptions.RepositoryWriteException;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.layout.PatternLayout;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.dao.DataIntegrityViolationException;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class JpaUserAdapterTest {
    private JpaUserRepository jpa;
    private Scheduler scheduler;
    private JpaUserAdapter adapter;
    private CapturingAppender appender;
    private Logger logger;
    private boolean previousAdditive;
    private Level previousLevel;

    @BeforeEach
    void setUp() {
        jpa = mock(JpaUserRepository.class);
        scheduler = Schedulers.newBoundedElastic(2, 10, "users-jpa-test");
        adapter = new JpaUserAdapter(jpa, scheduler);
        appender = new CapturingAppender();
        appender.start();
        logger = (Logger) LogManager.getLogger(JpaUserAdapter.class);
        previousAdditive = logger.isAdditive();
        previousLevel = logger.getLevel();
        logger.setAdditive(false);
        logger.setLevel(Level.INFO);
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.removeAppender(appender);
        logger.setAdditive(previousAdditive);
        logger.setLevel(previousLevel);
        appender.stop();
        scheduler.dispose();
    }

    @Test
    void saveIsLazyAndRunsJpaOutsideReactiveEventThreads() {
        User user = user();
        AtomicReference<String> thread = new AtomicReference<>();
        when(jpa.saveAndFlush(any())).thenAnswer(invocation -> {
            assertFalse(Schedulers.isInNonBlockingThread());
            thread.set(Thread.currentThread().getName());
            UserJpaEntity entity = invocation.getArgument(0);
            entity.version = 0L;
            return entity;
        });
        Mono<User> result = adapter.save(user);
        verifyNoInteractions(jpa);
        assertTrue(appender.events.isEmpty());

        StepVerifier.create(result.subscribeOn(Schedulers.parallel()))
                .assertNext(saved -> {
                    assertEquals(user.getId(), saved.getId());
                    assertEquals(0L, saved.snapshot().version());
                }).verifyComplete();

        assertTrue(thread.get().startsWith("users-jpa-test"));
        assertEquals(2, appender.events.size());
        assertLog(Level.INFO, "outcome=started");
        assertLog(Level.INFO, "outcome=completed");
        assertFalse(messages().contains(user.getEmail().value()));
        assertFalse(messages().contains(user.getDisplayName()));
        String firstId = appender.events.getFirst().getMessage().getFormattedMessage().split("operationId=")[1].split(" ")[0];
        assertTrue(appender.events.getLast().getMessage().getFormattedMessage().contains("operationId=" + firstId));
    }

    @Test
    void duplicateEmailFailurePreservesCauseWithoutLoggingDatabaseValues() {
        RuntimeException failure = new DataIntegrityViolationException("Duplicate entry 'private@example.com'");
        when(jpa.saveAndFlush(any())).thenThrow(failure);

        StepVerifier.create(adapter.save(user()))
                .expectErrorSatisfies(error -> {
                    assertInstanceOf(RepositoryWriteException.class, error);
                    assertSame(failure, error.getCause());
                }).verify();

        assertLog(Level.ERROR, "outcome=failed");
        assertFalse(messages().contains("private@example.com"));
        assertTrue(appender.events.stream().allMatch(event -> event.getThrown() == null));
        assertFalse(messages().contains("outcome=completed"));
    }

    @Test
    void lookupsAndExistenceChecksTreatAbsenceAsNormal() {
        UUID id = UUID.randomUUID();
        Email email = new Email("Missing@Example.com");
        when(jpa.findById(id)).thenReturn(Optional.empty());
        when(jpa.findByEmail(email.value())).thenReturn(Optional.empty());
        when(jpa.existsById(id)).thenReturn(false);
        when(jpa.existsByEmail(email.value())).thenReturn(false);

        StepVerifier.create(adapter.findById(id)).verifyComplete();
        StepVerifier.create(adapter.findByEmail(email)).verifyComplete();
        StepVerifier.create(adapter.existsById(id)).expectNext(false).verifyComplete();
        StepVerifier.create(adapter.existsByEmail(email)).expectNext(false).verifyComplete();

        assertEquals(4, appender.events.stream().filter(event -> event.getMessage().getFormattedMessage()
                .contains("outcome=not_found")).count());
        assertTrue(appender.events.stream().noneMatch(event -> event.getLevel() == Level.ERROR));
    }

    @Test
    void collectionsDelegateToJpaAndPreserveEmptyResults() {
        Instant cutoff = Instant.parse("2026-01-01T00:00:00.123456789Z");
        when(jpa.findAll()).thenReturn(List.of());
        when(jpa.findByStatus(UserStatus.ACTIVE)).thenReturn(List.of());
        when(jpa.findByStatusAndDeletionScheduledAtLessThanEqual(UserStatus.DELETION_SCHEDULED,
                cutoff.truncatedTo(ChronoUnit.MICROS))).thenReturn(List.of());

        StepVerifier.create(adapter.findAll()).verifyComplete();
        StepVerifier.create(adapter.findByStatus(UserStatus.ACTIVE)).verifyComplete();
        StepVerifier.create(adapter.findDueForDeletion(cutoff)).verifyComplete();

        verify(jpa).findByStatusAndDeletionScheduledAtLessThanEqual(
                UserStatus.DELETION_SCHEDULED, cutoff.truncatedTo(ChronoUnit.MICROS));
        assertTrue(appender.events.stream().noneMatch(event -> event.getLevel() == Level.ERROR));
    }

    @Test
    void successfulReadsMapEveryResult() {
        User user = user();
        UserJpaEntity entity = UserJpaMapper.toEntity(user);
        when(jpa.findById(user.getId())).thenReturn(Optional.of(entity));
        when(jpa.findByEmail(user.getEmail().value())).thenReturn(Optional.of(entity));
        when(jpa.findAll()).thenReturn(List.of(entity));
        when(jpa.findByStatus(UserStatus.PENDING)).thenReturn(List.of(entity));
        when(jpa.existsById(user.getId())).thenReturn(true);
        when(jpa.existsByEmail(user.getEmail().value())).thenReturn(true);

        StepVerifier.create(adapter.findById(user.getId())).assertNext(found -> assertEquals(user.getId(), found.getId())).verifyComplete();
        StepVerifier.create(adapter.findByEmail(user.getEmail())).expectNextCount(1).verifyComplete();
        StepVerifier.create(adapter.findAll()).expectNextCount(1).verifyComplete();
        StepVerifier.create(adapter.findByStatus(UserStatus.PENDING)).expectNextCount(1).verifyComplete();
        StepVerifier.create(adapter.existsById(user.getId())).expectNext(true).verifyComplete();
        StepVerifier.create(adapter.existsByEmail(user.getEmail())).expectNext(true).verifyComplete();
    }

    @ParameterizedTest
    @EnumSource(ReadOperation.class)
    void everyReadFailureUsesTheSharedReadException(ReadOperation operation) {
        RuntimeException failure = new IllegalStateException("Database unavailable");
        UUID id = UUID.randomUUID();
        Email email = new Email("user@example.com");
        Instant cutoff = Instant.now().truncatedTo(ChronoUnit.MICROS);
        Mono<?> result = switch (operation) {
            case BY_ID -> { when(jpa.findById(id)).thenThrow(failure); yield adapter.findById(id); }
            case BY_EMAIL -> { when(jpa.findByEmail(email.value())).thenThrow(failure); yield adapter.findByEmail(email); }
            case ALL -> { when(jpa.findAll()).thenThrow(failure); yield adapter.findAll().collectList(); }
            case BY_STATUS -> { when(jpa.findByStatus(UserStatus.ACTIVE)).thenThrow(failure); yield adapter.findByStatus(UserStatus.ACTIVE).collectList(); }
            case DUE -> { when(jpa.findByStatusAndDeletionScheduledAtLessThanEqual(UserStatus.DELETION_SCHEDULED, cutoff)).thenThrow(failure); yield adapter.findDueForDeletion(cutoff).collectList(); }
            case EXISTS_ID -> { when(jpa.existsById(id)).thenThrow(failure); yield adapter.existsById(id); }
            case EXISTS_EMAIL -> { when(jpa.existsByEmail(email.value())).thenThrow(failure); yield adapter.existsByEmail(email); }
        };

        StepVerifier.create(result).expectErrorSatisfies(error -> {
            assertInstanceOf(RepositoryReadException.class, error);
            assertSame(failure, error.getCause());
        }).verify();
        assertLog(Level.INFO, "outcome=started");
        assertLog(Level.ERROR, "outcome=failed");
    }

    @Test
    void immediateDeletionIsRejectedAndNeverCallsJpa() {
        StepVerifier.create(adapter.deleteById(UUID.randomUUID()))
                .expectError(ImmediateUserDeletionException.class).verify();

        verifyNoInteractions(jpa);
        assertLog(Level.WARN, "outcome=rejected");
    }

    @Test
    void cancellingAQueuedReadLogsCancellationWithoutCallingJpa() throws InterruptedException {
        Scheduler single = Schedulers.newSingle("queued-jpa-test");
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try {
            single.schedule(() -> {
                entered.countDown();
                try { release.await(); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            });
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            JpaUserAdapter queued = new JpaUserAdapter(jpa, single);
            StepVerifier.create(queued.findById(UUID.randomUUID())).thenCancel().verify();
            verifyNoInteractions(jpa);
            assertLog(Level.WARN, "outcome=cancelled");
        } finally {
            release.countDown();
            single.dispose();
        }
    }

    private void assertLog(Level level, String text) {
        assertTrue(appender.events.stream().anyMatch(event -> event.getLevel() == level
                && event.getMessage().getFormattedMessage().contains(text)), messages());
    }

    private String messages() {
        return appender.events.stream().map(event -> event.getMessage().getFormattedMessage()).toList().toString();
    }

    private static User user() {
        return User.register(UUID.randomUUID(), new Email("private@example.com"), "Private User");
    }

    private enum ReadOperation { BY_ID, BY_EMAIL, ALL, BY_STATUS, DUE, EXISTS_ID, EXISTS_EMAIL }

    private static final class CapturingAppender extends AbstractAppender {
        private final List<LogEvent> events = new CopyOnWriteArrayList<>();

        private CapturingAppender() {
            super("capturing-users", null, PatternLayout.createDefaultLayout(), false, Property.EMPTY_ARRAY);
        }

        @Override
        public void append(LogEvent event) {
            events.add(event.toImmutable());
        }
    }
}
