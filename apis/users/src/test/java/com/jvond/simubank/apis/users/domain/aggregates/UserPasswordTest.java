package com.jvond.simubank.apis.users.domain.aggregates;

import com.jvond.simubank.apis.users.domain.valueobjects.*;
import com.jvond.simubank.apis.users.domain.exceptions.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class UserPasswordTest {
    @Test
    void createsAndChangesOnlyEncodedCredentialsAndPreservesStatus() {
        var clock = new MutableClock();
        var user = user(clock);
        assertTrue(user.getPasswordHash().isEmpty());
        user.createPassword(new PasswordHash("first-test-hash"));
        Instant first = user.getPasswordUpdatedAt().orElseThrow();
        assertThrows(InvalidUserStateException.class,
            () -> user.createPassword(new PasswordHash("replacement-test-hash")));
        clock.now = clock.now.plusSeconds(1);
        user.changePassword(new PasswordHash("second-test-hash"));
        assertEquals(UserStatus.PENDING, user.getStatus());
        assertEquals("second-test-hash", user.getPasswordHash().orElseThrow().value());
        assertTrue(user.getPasswordUpdatedAt().orElseThrow().isAfter(first));
        assertEquals(user.getUpdatedAt(), user.getPasswordUpdatedAt().orElseThrow());
        var restored = User.restore(user.snapshot());
        assertEquals(user.snapshot(), restored.snapshot());
        assertFalse(user.snapshot().toString().contains("second-test-hash"));
    }

    @Test
    void inactiveBlockedAndScheduledUsersCannotCreateOrChangePasswords() {
        for (var status : new UserStatus[]{UserStatus.INACTIVE, UserStatus.BLOCKED,
                UserStatus.DELETION_SCHEDULED}) {
            var without = user(new MutableClock());
            setStatus(without, status);
            assertThrows(InvalidUserStateException.class,
                () -> without.createPassword(new PasswordHash("test-hash")));
            var existing = user(new MutableClock());
            existing.createPassword(new PasswordHash("test-hash"));
            setStatus(existing, status);
            var snapshot = existing.snapshot();
            assertThrows(InvalidUserStateException.class,
                () -> existing.changePassword(new PasswordHash("other-test-hash")));
            assertEquals(snapshot, existing.snapshot());
        }
    }

    @Test
    void legacyUsersCannotChangeMissingCredentialsAndNullHashesNeverMutateState() {
        var user = user(new MutableClock());
        var before = user.snapshot();
        assertThrows(InvalidUserStateException.class,
            () -> user.changePassword(new PasswordHash("new-test-hash")));
        assertThrows(InvalidUserDataException.class, () -> user.createPassword(null));
        assertEquals(before, user.snapshot());
        user.createPassword(new PasswordHash("test-hash"));
        before = user.snapshot();
        assertThrows(InvalidUserDataException.class, () -> user.changePassword(null));
        assertEquals(before, user.snapshot());
    }

    @Test
    void snapshotRejectsMissingOrInconsistentCredentialTimestamps() {
        var user = user(new MutableClock());
        var s = user.snapshot();
        var hash = new PasswordHash("test-hash");
        assertThrows(InvalidUserDataException.class, () -> copy(s, hash, null));
        assertThrows(InvalidUserDataException.class, () -> copy(s, null, s.createdAt()));
        assertThrows(InvalidUserDataException.class, () -> copy(s, hash, s.createdAt().minusNanos(1)));
        assertThrows(InvalidUserDataException.class, () -> copy(s, hash, s.updatedAt().plusNanos(1)));
    }

    private UserState copy(UserState s, PasswordHash hash, Instant at) {
        return new UserState(s.id(), s.email(), s.displayName(), s.status(), s.createdAt(), s.updatedAt(),
            s.deactivatedAt(), s.deletionRequestedAt(), s.deletionScheduledAt(), s.statusBeforeBlocking(),
            s.statusBeforeDeletion(), s.version(), hash, at);
    }

    private User user(Clock clock) {
        return User.register(UUID.randomUUID(), new Email("user@example.invalid"), "User", clock);
    }

    private void setStatus(User user, UserStatus status) {
        switch (status) {
            case INACTIVE -> user.deactivate();
            case BLOCKED -> user.block();
            case DELETION_SCHEDULED -> user.scheduleDeletion();
            default -> throw new IllegalArgumentException();
        }
    }

    private static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-09T00:00:00Z");

        public Instant instant() {
            return now;
        }

        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
