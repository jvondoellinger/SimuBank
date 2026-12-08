package com.jvond.simubank.apis.users.domain.aggregates;

import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserStateException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UserTest {

    private static final Instant NOW = Instant.parse("2026-01-01T12:00:00Z");

    @Test
    void registrationCreatesAPendingUserWithoutAccess() {
        User user = newUser();

        assertEquals(UserStatus.PENDING, user.getStatus());
        assertFalse(user.canAccess());
        assertEquals(NOW, user.getCreatedAt());
        assertTrue(user.getDeletionScheduledAt().isEmpty());
    }

    @ParameterizedTest
    @EnumSource(UserStatus.class)
    void onlyActiveUsersCanAccess(UserStatus status) {
        assertEquals(status == UserStatus.ACTIVE, userInStatus(status).canAccess());
    }

    @Test
    void pendingUserDoesNotBecomeActiveByBeingBlockedAndUnblocked() {
        User user = newUser();
        user.block(NOW);
        user.unblock(NOW);

        assertEquals(UserStatus.PENDING, user.getStatus());
        assertFalse(user.canAccess());
    }

    @Test
    void unblockingAnActiveUserRestoresAccess() {
        User user = userInStatus(UserStatus.ACTIVE);
        user.block(NOW);
        user.unblock(NOW);

        assertTrue(user.canAccess());
    }

    @Test
    void blockedUserCannotBypassTheBlockThroughActivationOrDeactivation() {
        User user = userInStatus(UserStatus.BLOCKED);

        assertThrows(InvalidUserStateException.class, () -> user.activate(NOW));
        assertThrows(InvalidUserStateException.class, () -> user.deactivate(NOW));
        assertEquals(UserStatus.BLOCKED, user.getStatus());
    }

    @Test
    void deactivationPreservesIdentityAndAllowsExplicitReactivation() {
        User user = userInStatus(UserStatus.ACTIVE);
        UUID id = user.getId();
        Email email = user.getEmail();
        Instant deactivatedAt = NOW.plusSeconds(1);

        user.deactivate(deactivatedAt);

        assertEquals(UserStatus.INACTIVE, user.getStatus());
        assertFalse(user.canAccess());
        assertEquals(deactivatedAt, user.getDeactivatedAt().orElseThrow());
        assertEquals(id, user.getId());
        assertEquals(email, user.getEmail());

        user.activate(deactivatedAt.plusSeconds(1));
        assertTrue(user.canAccess());
        assertEquals(deactivatedAt, user.getDeactivatedAt().orElseThrow());
    }

    @ParameterizedTest
    @EnumSource(value = UserStatus.class, names = "DELETION_SCHEDULED", mode = EnumSource.Mode.EXCLUDE)
    void schedulingDeletionDisablesEveryStatusAndWaitsNinetyFullDays(UserStatus previousStatus) {
        User user = userInStatus(previousStatus);
        Instant requestedAt = NOW.plusSeconds(1);
        Instant dueAt = requestedAt.plus(Duration.ofDays(90));

        user.scheduleDeletion(requestedAt);

        assertEquals(UserStatus.DELETION_SCHEDULED, user.getStatus());
        assertFalse(user.canAccess());
        assertEquals(requestedAt, user.getDeletionRequestedAt().orElseThrow());
        assertEquals(dueAt, user.getDeletionScheduledAt().orElseThrow());
        assertFalse(user.isDeletionDue(requestedAt));
        assertFalse(user.isDeletionDue(dueAt.minusNanos(1)));
        assertTrue(user.isDeletionDue(dueAt));
        assertTrue(user.isDeletionDue(dueAt.plusSeconds(1)));
    }

    @Test
    void scheduledUserCannotBeActivatedOrEditedAndCannotShortenTheDelay() {
        User user = userInStatus(UserStatus.DELETION_SCHEDULED);
        Instant scheduledAt = user.getDeletionScheduledAt().orElseThrow();

        assertThrows(InvalidUserStateException.class, () -> user.activate(NOW));
        assertThrows(InvalidUserStateException.class, () -> user.deactivate(NOW));
        assertThrows(InvalidUserStateException.class, () -> user.block(NOW));
        assertThrows(InvalidUserStateException.class, () -> user.unblock(NOW));
        assertThrows(InvalidUserStateException.class,
                () -> user.updateProfile(new Email("updated@example.com"), "Updated", NOW));
        assertThrows(InvalidUserStateException.class, () -> user.scheduleDeletion(NOW));
        assertEquals(scheduledAt, user.getDeletionScheduledAt().orElseThrow());
    }

    @ParameterizedTest
    @EnumSource(value = UserStatus.class, names = "DELETION_SCHEDULED", mode = EnumSource.Mode.EXCLUDE)
    void cancelingDeletionRestoresThePreviousStatus(UserStatus previousStatus) {
        User user = userInStatus(previousStatus);
        user.scheduleDeletion(NOW);
        user.cancelDeletion(NOW.plusSeconds(1));

        assertEquals(previousStatus, user.getStatus());
        assertEquals(previousStatus == UserStatus.ACTIVE, user.canAccess());
        assertTrue(user.getDeletionRequestedAt().isEmpty());
        assertTrue(user.getDeletionScheduledAt().isEmpty());
        assertFalse(user.isDeletionDue(NOW.plus(Duration.ofDays(100))));
    }

    @Test
    void cancelingDeletionDoesNotRemoveAnExistingBlock() {
        User user = newUser();
        user.block(NOW);
        user.scheduleDeletion(NOW);
        user.cancelDeletion(NOW);

        assertEquals(UserStatus.BLOCKED, user.getStatus());
        user.unblock(NOW);
        assertEquals(UserStatus.PENDING, user.getStatus());
    }

    @Test
    void aNewDeletionRequestAfterCancellationStartsANewNinetyDayDelay() {
        User user = newUser();
        user.scheduleDeletion(NOW);
        user.cancelDeletion(NOW.plus(Duration.ofDays(10)));
        Instant requestedAgainAt = NOW.plus(Duration.ofDays(11));
        user.scheduleDeletion(requestedAgainAt);

        assertEquals(requestedAgainAt.plus(Duration.ofDays(90)),
                user.getDeletionScheduledAt().orElseThrow());
    }

    @Test
    void invalidProfileChangeDoesNotPartiallyChangeTheUser() {
        User user = newUser();
        Email originalEmail = user.getEmail();

        assertThrows(InvalidUserDataException.class,
                () -> user.updateProfile(new Email("new@example.com"), " ", NOW.plusSeconds(1)));

        assertEquals(originalEmail, user.getEmail());
        assertEquals("Test User", user.getDisplayName());
        assertEquals(NOW, user.getUpdatedAt());
    }

    @Test
    void changesCannotMoveTimeBackwards() {
        User user = newUser();
        user.activate(NOW.plusSeconds(10));

        assertThrows(InvalidUserDataException.class, () -> user.scheduleDeletion(NOW));
        assertTrue(user.canAccess());
        assertTrue(user.getDeletionScheduledAt().isEmpty());
    }

    @Test
    void registrationRejectsMissingIdentityAndInvalidDisplayName() {
        assertThrows(InvalidUserDataException.class,
                () -> User.register(null, new Email("user@example.com"), "Test User", NOW));
        assertThrows(InvalidUserDataException.class,
                () -> User.register(UUID.randomUUID(), null, "Test User", NOW));
        assertThrows(InvalidUserDataException.class,
                () -> User.register(UUID.randomUUID(), new Email("user@example.com"), " ", NOW));
    }

    private static User newUser() {
        return User.register(UUID.randomUUID(), new Email("user@example.com"), "Test User", NOW);
    }

    private static User userInStatus(UserStatus status) {
        User user = newUser();
        switch (status) {
            case PENDING -> { }
            case ACTIVE -> user.activate(NOW);
            case BLOCKED -> user.block(NOW);
            case INACTIVE -> user.deactivate(NOW);
            case DELETION_SCHEDULED -> user.scheduleDeletion(NOW);
        }
        return user;
    }
}
