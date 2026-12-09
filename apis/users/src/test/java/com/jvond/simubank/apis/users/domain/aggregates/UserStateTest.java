package com.jvond.simubank.apis.users.domain.aggregates;

import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UserStateTest {
    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void corruptedBlockHistoryIsRejectedInsteadOfRestoringAnUnrestrictedUser() {
        assertThrows(InvalidUserDataException.class, () -> state(UserStatus.BLOCKED, null, null, null, null));
    }

    @Test
    void restoredDeletionCannotBeScheduledBeforeTheFullDelay() {
        assertThrows(InvalidUserDataException.class, () -> state(UserStatus.DELETION_SCHEDULED,
                CREATED, CREATED.plus(User.DELETION_DELAY).minusNanos(1), null, UserStatus.ACTIVE));
    }

    @Test
    void unrelatedDeletionDataCannotBeAttachedToAnActiveUser() {
        assertThrows(InvalidUserDataException.class, () -> state(UserStatus.ACTIVE,
                CREATED, CREATED.plus(User.DELETION_DELAY), null, UserStatus.PENDING));
    }

    @Test
    void inactiveUsersRequireADeactivationTimestamp() {
        assertThrows(InvalidUserDataException.class, () -> state(UserStatus.INACTIVE, null, null, null, null));
    }

    @Test
    void restorationDoesNotResetDatesOrStatus() {
        UserState state = state(UserStatus.DELETION_SCHEDULED, CREATED, CREATED.plus(User.DELETION_DELAY),
                UserStatus.PENDING, UserStatus.BLOCKED);
        User restored = User.restore(state);
        assertEquals(state, restored.snapshot());
        assertFalse(restored.canAccess());
        restored.cancelDeletion();
        assertEquals(UserStatus.BLOCKED, restored.getStatus());
        restored.unblock();
        assertEquals(UserStatus.PENDING, restored.getStatus());
    }

    private UserState state(UserStatus status, Instant requested, Instant scheduled,
                            UserStatus beforeBlocking, UserStatus beforeDeletion) {
        return new UserState(UUID.randomUUID(), new Email("user@example.com"), "Test User", status,
                CREATED, CREATED, null, requested, scheduled, beforeBlocking, beforeDeletion, 0L, null, null);
    }
}
