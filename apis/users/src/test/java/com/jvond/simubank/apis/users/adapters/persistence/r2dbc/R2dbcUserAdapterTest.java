package com.jvond.simubank.apis.users.adapters.persistence.r2dbc;

import com.jvond.simubank.apis.users.adapters.persistence.R2dbcUserAdapter;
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
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class R2dbcUserAdapterTest {
    private R2dbcUserRepository r2dbc;
    private R2dbcUserAdapter adapter;
    private CapturingAppender appender;
    private Logger logger;
    private boolean previousAdditive;
    private Level previousLevel;

    @BeforeEach
    void setUp() {
        r2dbc = mock(R2dbcUserRepository.class);
        adapter = new R2dbcUserAdapter(r2dbc);
        appender = new CapturingAppender();
        appender.start();
        logger = (Logger) LogManager.getLogger(R2dbcUserAdapter.class);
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
    }

    @Test
    void saveIsLazyAndRemainsOnTheReactiveSubscriberThread() {
        User user = user();
        AtomicReference<String> thread = new AtomicReference<>();
        when(r2dbc.save(any())).thenAnswer(invocation -> {
            assertTrue(Schedulers.isInNonBlockingThread());
            thread.set(Thread.currentThread().getName());
            UserR2dbcEntity entity = invocation.getArgument(0);
            entity.version = 0L;
            return Mono.just(entity);
        });
        Mono<User> result = adapter.save(user);
        verifyNoInteractions(r2dbc);
        assertTrue(appender.events.isEmpty());

        StepVerifier.create(result.subscribeOn(Schedulers.parallel())).assertNext(saved -> {
            assertEquals(user.getId(), saved.getId());
            assertEquals(0L, saved.snapshot().version());
        }).verifyComplete();

        assertTrue(thread.get().startsWith("parallel-"));
        assertEquals(2, appender.events.size());
        assertLog(Level.INFO, "outcome=started");
        assertLog(Level.INFO, "outcome=completed");
        assertFalse(messages().contains(user.getEmail().value()));
        assertFalse(messages().contains(user.getDisplayName()));
        String firstId = appender.events.getFirst().getMessage().getFormattedMessage().split("operationId=")[1]
            .split(" ")[0];
        assertTrue(
            appender.events.getLast().getMessage().getFormattedMessage().contains("operationId=" + firstId));
    }

    @Test
    void duplicateEmailFailurePreservesCauseWithoutLoggingDatabaseValues() {
        RuntimeException failure = new DataIntegrityViolationException("Duplicate entry 'private@example.com'");
        when(r2dbc.save(any())).thenThrow(failure);

        StepVerifier.create(adapter.save(user())).expectErrorSatisfies(error -> {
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
        when(r2dbc.findById(id)).thenReturn(Mono.empty());
        when(r2dbc.findByEmail(email.value())).thenReturn(Mono.empty());
        when(r2dbc.existsById(id)).thenReturn(Mono.just(false));
        when(r2dbc.existsByEmail(email.value())).thenReturn(Mono.just(false));

        StepVerifier.create(adapter.findById(id)).verifyComplete();
        StepVerifier.create(adapter.findByEmail(email)).verifyComplete();
        StepVerifier.create(adapter.existsById(id)).expectNext(false).verifyComplete();
        StepVerifier.create(adapter.existsByEmail(email)).expectNext(false).verifyComplete();

        assertEquals(4,
            appender.events.stream()
                .filter(event -> event.getMessage().getFormattedMessage().contains("outcome=not_found"))
                .count());
        assertTrue(appender.events.stream().noneMatch(event -> event.getLevel() == Level.ERROR));
    }

    @Test
    void collectionsDelegateToR2dbcAndPreserveEmptyResults() {
        Instant cutoff = Instant.parse("2026-01-01T00:00:00.123456789Z");
        when(r2dbc.findAll()).thenReturn(reactor.core.publisher.Flux.empty());
        when(r2dbc.findByStatus(UserStatus.ACTIVE)).thenReturn(reactor.core.publisher.Flux.empty());
        when(r2dbc.findByStatusAndDeletionScheduledAtLessThanEqual(UserStatus.DELETION_SCHEDULED,
            cutoff.truncatedTo(ChronoUnit.MICROS))).thenReturn(reactor.core.publisher.Flux.empty());

        StepVerifier.create(adapter.findAll()).verifyComplete();
        StepVerifier.create(adapter.findByStatus(UserStatus.ACTIVE)).verifyComplete();
        StepVerifier.create(adapter.findDueForDeletion(cutoff)).verifyComplete();

        verify(r2dbc).findByStatusAndDeletionScheduledAtLessThanEqual(UserStatus.DELETION_SCHEDULED,
            cutoff.truncatedTo(ChronoUnit.MICROS));
        assertTrue(appender.events.stream().noneMatch(event -> event.getLevel() == Level.ERROR));
    }

    @Test
    void successfulReadsMapEveryResult() {
        User user = user();
        UserR2dbcEntity entity = UserR2dbcMapper.toEntity(user);
        when(r2dbc.findById(user.getId())).thenReturn(Mono.just(entity));
        when(r2dbc.findByEmail(user.getEmail().value())).thenReturn(Mono.just(entity));
        when(r2dbc.findAll()).thenReturn(reactor.core.publisher.Flux.just(entity));
        when(r2dbc.findByStatus(UserStatus.PENDING)).thenReturn(reactor.core.publisher.Flux.just(entity));
        when(r2dbc.existsById(user.getId())).thenReturn(Mono.just(true));
        when(r2dbc.existsByEmail(user.getEmail().value())).thenReturn(Mono.just(true));

        StepVerifier.create(adapter.findById(user.getId()))
            .assertNext(found -> assertEquals(user.getId(), found.getId()))
            .verifyComplete();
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
            case BY_ID -> {
                when(r2dbc.findById(id)).thenThrow(failure);
                yield adapter.findById(id);
            }
            case BY_EMAIL -> {
                when(r2dbc.findByEmail(email.value())).thenThrow(failure);
                yield adapter.findByEmail(email);
            }
            case ALL -> {
                when(r2dbc.findAll()).thenThrow(failure);
                yield adapter.findAll().collectList();
            }
            case BY_STATUS -> {
                when(r2dbc.findByStatus(UserStatus.ACTIVE)).thenThrow(failure);
                yield adapter.findByStatus(UserStatus.ACTIVE).collectList();
            }
            case DUE -> {
                when(r2dbc.findByStatusAndDeletionScheduledAtLessThanEqual(UserStatus.DELETION_SCHEDULED, cutoff))
                    .thenThrow(failure);
                yield adapter.findDueForDeletion(cutoff).collectList();
            }
            case EXISTS_ID -> {
                when(r2dbc.existsById(id)).thenThrow(failure);
                yield adapter.existsById(id);
            }
            case EXISTS_EMAIL -> {
                when(r2dbc.existsByEmail(email.value())).thenThrow(failure);
                yield adapter.existsByEmail(email);
            }
        };

        StepVerifier.create(result).expectErrorSatisfies(error -> {
            assertInstanceOf(RepositoryReadException.class, error);
            assertSame(failure, error.getCause());
        }).verify();
        assertLog(Level.INFO, "outcome=started");
        assertLog(Level.ERROR, "outcome=failed");
    }

    @Test
    void immediateDeletionIsRejectedAndNeverCallsR2dbc() {
        StepVerifier.create(adapter.deleteById(UUID.randomUUID()))
            .expectError(ImmediateUserDeletionException.class)
            .verify();

        verifyNoInteractions(r2dbc);
        assertLog(Level.WARN, "outcome=rejected");
    }

    @Test
    void cancellationIsPropagatedAndLoggedWithoutSuccess() {
        UUID id = UUID.randomUUID();
        var cancelled = new java.util.concurrent.atomic.AtomicBoolean();
        when(r2dbc.findById(id)).thenReturn(Mono.<UserR2dbcEntity>never().doOnCancel(() -> cancelled.set(true)));
        StepVerifier.create(adapter.findById(id)).thenCancel().verify();
        assertTrue(cancelled.get());
        assertLog(Level.WARN, "outcome=cancelled");
        assertFalse(messages().contains("outcome=completed"));
    }

    @Test
    void streamingReadsHonorDemandAndDoNotBufferTheWholeResult() {
        var entity = UserR2dbcMapper.toEntity(user());
        var emitted = new java.util.concurrent.atomic.AtomicInteger();
        when(r2dbc.findAll()).thenReturn(
            reactor.core.publisher.Flux.just(entity, entity).doOnNext(value -> emitted.incrementAndGet()));
        StepVerifier.create(adapter.findAll(), 0)
            .then(() -> assertEquals(0, emitted.get()))
            .thenRequest(1)
            .expectNextCount(1)
            .then(() -> assertEquals(1, emitted.get()))
            .thenRequest(1)
            .expectNextCount(1)
            .verifyComplete();
        assertLog(Level.INFO, "resultCount=2");
    }

    private void assertLog(Level level, String text) {
        assertTrue(
            appender.events.stream()
                .anyMatch(
                    event -> event.getLevel() == level && event.getMessage().getFormattedMessage().contains(text)),
            messages());
    }

    private String messages() {
        return appender.events.stream().map(event -> event.getMessage().getFormattedMessage()).toList().toString();
    }

    private static User user() {
        return User.register(UUID.randomUUID(), new Email("private@example.com"), "Private User");
    }

    private enum ReadOperation {
        BY_ID, BY_EMAIL, ALL, BY_STATUS, DUE, EXISTS_ID, EXISTS_EMAIL
    }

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
