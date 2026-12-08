package com.jvond.simubank.apis.users.domain.aggregates;

import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserStateException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UserTest {

    private static final Instant NOW = Instant.parse("2026-01-01T12:00:00Z");
    private final MutableClock clock = new MutableClock(NOW);

    @Test
    void registrationCreatesAPendingUserWithoutAccess() {
        User user = newUser();

        assertEquals(UserStatus.PENDING, user.getStatus());
        assertFalse(user.canAccess());
        assertEquals(NOW, user.getCreatedAt());
        assertTrue(user.getDeletionScheduledAt().isEmpty());
    }

    @Test
    void publicRegistrationAndSchedulingUseTheCurrentSystemTime() {
        Instant before = Instant.now();
        User user = User.register(UUID.randomUUID(), new Email("user@example.com"), "Test User");
        user.scheduleDeletion();
        Instant after = Instant.now();
        Instant requestedAt = user.getDeletionRequestedAt().orElseThrow();

        assertFalse(user.getCreatedAt().isBefore(before));
        assertFalse(requestedAt.isBefore(user.getCreatedAt()));
        assertFalse(requestedAt.isAfter(after));
        assertEquals(requestedAt.plus(Duration.ofDays(90)), user.getDeletionScheduledAt().orElseThrow());
    }

    @ParameterizedTest
    @EnumSource(UserStatus.class)
    void onlyActiveUsersCanAccess(UserStatus status) {
        assertEquals(status == UserStatus.ACTIVE, userInStatus(status).canAccess());
    }

    @Test
    void pendingUserDoesNotBecomeActiveByBeingBlockedAndUnblocked() {
        User user = newUser();
        user.block();
        user.unblock();

        assertEquals(UserStatus.PENDING, user.getStatus());
        assertFalse(user.canAccess());
    }

    @Test
    void unblockingAnActiveUserRestoresAccess() {
        User user = userInStatus(UserStatus.ACTIVE);
        user.block();
        user.unblock();

        assertTrue(user.canAccess());
    }

    @Test
    void blockedUserCannotBypassTheBlockThroughActivationOrDeactivation() {
        User user = userInStatus(UserStatus.BLOCKED);

        assertThrows(InvalidUserStateException.class, () -> user.activate());
        assertThrows(InvalidUserStateException.class, () -> user.deactivate());
        assertEquals(UserStatus.BLOCKED, user.getStatus());
    }

    @Test
    void deactivationPreservesIdentityAndAllowsExplicitReactivation() {
        User user = userInStatus(UserStatus.ACTIVE);
        UUID id = user.getId();
        Email email = user.getEmail();
        Instant deactivatedAt = NOW.plusSeconds(1);

        clock.setInstant(deactivatedAt);
        user.deactivate();

        assertEquals(UserStatus.INACTIVE, user.getStatus());
        assertFalse(user.canAccess());
        assertEquals(deactivatedAt, user.getDeactivatedAt().orElseThrow());
        assertEquals(id, user.getId());
        assertEquals(email, user.getEmail());

        clock.setInstant(deactivatedAt.plusSeconds(1));
        user.activate();
        assertTrue(user.canAccess());
        assertEquals(deactivatedAt, user.getDeactivatedAt().orElseThrow());
    }

    @ParameterizedTest
    @EnumSource(value = UserStatus.class, names = "DELETION_SCHEDULED", mode = EnumSource.Mode.EXCLUDE)
    void schedulingDeletionDisablesEveryStatusAndWaitsNinetyFullDays(UserStatus previousStatus) {
        User user = userInStatus(previousStatus);
        Instant requestedAt = NOW.plusSeconds(1);
        Instant dueAt = requestedAt.plus(Duration.ofDays(90));

        clock.setInstant(requestedAt);
        user.scheduleDeletion();

        assertEquals(UserStatus.DELETION_SCHEDULED, user.getStatus());
        assertFalse(user.canAccess());
        assertEquals(requestedAt, user.getDeletionRequestedAt().orElseThrow());
        assertEquals(dueAt, user.getDeletionScheduledAt().orElseThrow());
        assertFalse(user.isDeletionDue());
        clock.setInstant(dueAt.minusNanos(1));
        assertFalse(user.isDeletionDue());
        clock.setInstant(dueAt);
        assertTrue(user.isDeletionDue());
        clock.setInstant(dueAt.plusSeconds(1));
        assertTrue(user.isDeletionDue());
    }

    @Test
    void scheduledUserCannotBeActivatedOrEditedAndCannotShortenTheDelay() {
        User user = userInStatus(UserStatus.DELETION_SCHEDULED);
        Instant scheduledAt = user.getDeletionScheduledAt().orElseThrow();

        assertThrows(InvalidUserStateException.class, () -> user.activate());
        assertThrows(InvalidUserStateException.class, () -> user.deactivate());
        assertThrows(InvalidUserStateException.class, () -> user.block());
        assertThrows(InvalidUserStateException.class, () -> user.unblock());
        assertThrows(InvalidUserStateException.class,
                () -> user.updateProfile(new Email("updated@example.com"), "Updated"));
        assertThrows(InvalidUserStateException.class, () -> user.scheduleDeletion());
        assertEquals(scheduledAt, user.getDeletionScheduledAt().orElseThrow());
    }

    @ParameterizedTest
    @EnumSource(value = UserStatus.class, names = "DELETION_SCHEDULED", mode = EnumSource.Mode.EXCLUDE)
    void cancelingDeletionRestoresThePreviousStatus(UserStatus previousStatus) {
        User user = userInStatus(previousStatus);
        user.scheduleDeletion();
        clock.setInstant(NOW.plusSeconds(1));
        user.cancelDeletion();

        assertEquals(previousStatus, user.getStatus());
        assertEquals(previousStatus == UserStatus.ACTIVE, user.canAccess());
        assertTrue(user.getDeletionRequestedAt().isEmpty());
        assertTrue(user.getDeletionScheduledAt().isEmpty());
        clock.setInstant(NOW.plus(Duration.ofDays(100)));
        assertFalse(user.isDeletionDue());
    }

    @Test
    void cancelingDeletionDoesNotRemoveAnExistingBlock() {
        User user = newUser();
        user.block();
        user.scheduleDeletion();
        user.cancelDeletion();

        assertEquals(UserStatus.BLOCKED, user.getStatus());
        user.unblock();
        assertEquals(UserStatus.PENDING, user.getStatus());
    }

    @Test
    void aNewDeletionRequestAfterCancellationStartsANewNinetyDayDelay() {
        User user = newUser();
        user.scheduleDeletion();
        clock.setInstant(NOW.plus(Duration.ofDays(10)));
        user.cancelDeletion();
        Instant requestedAgainAt = NOW.plus(Duration.ofDays(11));
        clock.setInstant(requestedAgainAt);
        user.scheduleDeletion();

        assertEquals(requestedAgainAt.plus(Duration.ofDays(90)),
                user.getDeletionScheduledAt().orElseThrow());
    }

    @Test
    void invalidProfileChangeDoesNotPartiallyChangeTheUser() {
        User user = newUser();
        Email originalEmail = user.getEmail();

        assertThrows(InvalidUserDataException.class,
                () -> user.updateProfile(new Email("new@example.com"), " "));

        assertEquals(originalEmail, user.getEmail());
        assertEquals("Test User", user.getDisplayName());
        assertEquals(NOW, user.getUpdatedAt());
    }

    @Test
    void changesCannotMoveTimeBackwards() {
        User user = newUser();
        clock.setInstant(NOW.plusSeconds(10));
        user.activate();
        clock.setInstant(NOW);

        assertThrows(InvalidUserDataException.class, () -> user.scheduleDeletion());
        assertTrue(user.canAccess());
        assertTrue(user.getDeletionScheduledAt().isEmpty());
    }

    @Test
    void registrationRejectsMissingIdentityAndInvalidDisplayName() {
        assertThrows(InvalidUserDataException.class,
                () -> User.register(null, new Email("user@example.com"), "Test User"));
        assertThrows(InvalidUserDataException.class,
                () -> User.register(UUID.randomUUID(), null, "Test User"));
        assertThrows(InvalidUserDataException.class,
                () -> User.register(UUID.randomUUID(), new Email("user@example.com"), " "));
    }

    private User newUser() {
        return User.register(UUID.randomUUID(), new Email("user@example.com"), "Test User", clock);
    }

    private User userInStatus(UserStatus status) {
        User user = newUser();
        switch (status) {
            case PENDING -> { }
            case ACTIVE -> user.activate();
            case BLOCKED -> user.block();
            case INACTIVE -> user.deactivate();
            case DELETION_SCHEDULED -> user.scheduleDeletion();
        }
        return user;
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant current) {
            this.current = current;
        }

        void setInstant(Instant current) {
            this.current = current;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(current, zone);
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
