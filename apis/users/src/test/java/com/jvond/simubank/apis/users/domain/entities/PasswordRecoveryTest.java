package com.jvond.simubank.apis.users.domain.entities;

import com.jvond.simubank.apis.users.domain.aggregates.*;
import com.jvond.simubank.apis.users.domain.exceptions.VerificationException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.UUID;

import static com.jvond.simubank.apis.users.domain.exceptions.VerificationException.Reason.*;
import static org.junit.jupiter.api.Assertions.*;

class PasswordRecoveryTest {
    private static final String FIRST = "a".repeat(64);
    private static final String NEXT = "b".repeat(64);
    private static final String WRONG = "c".repeat(64);
    private final MutableClock clock = new MutableClock();
    private final UUID id = UUID.randomUUID();

    @Test
    void wrongAttemptsAccumulateAcrossResendAndOnlyLockRecovery() {
        User user = user(1L);
        var recovery = PasswordRecovery.issue(user, FIRST, clock);
        for (int i = 0; i < 3; i++)
            assertFalse(recovery.verify(user, WRONG));
        assertEquals(RATE_LIMITED,
            assertThrows(VerificationException.class, () -> recovery.replace(user, NEXT)).getReason());
        clock.advance(Duration.ofMinutes(1));
        recovery.replace(user, NEXT);
        assertFalse(recovery.verify(user, FIRST));
        assertFalse(recovery.verify(user, WRONG));
        assertEquals(5, recovery.snapshot().failedAttempts());
        assertEquals(TOO_MANY_ATTEMPTS,
            assertThrows(VerificationException.class, () -> recovery.verify(user, NEXT)).getReason());
        assertTrue(user.canAccess());
        clock.advance(Duration.ofMinutes(15));
        assertEquals(RATE_LIMITED,
            assertThrows(VerificationException.class, () -> recovery.replace(user, FIRST)).getReason());
        clock.advance(Duration.ofMinutes(44));
        recovery.replace(user, FIRST);
        assertEquals(0, recovery.snapshot().failedAttempts());
        assertEquals(1, recovery.snapshot().requests());
        assertTrue(recovery.verify(user, FIRST));
    }

    @Test
    void onlyThreeRequestsAreAllowedPerHour() {
        User user = user(1L);
        var recovery = PasswordRecovery.issue(user, FIRST, clock);
        clock.advance(Duration.ofMinutes(1));
        recovery.replace(user, NEXT);
        clock.advance(Duration.ofMinutes(1));
        recovery.replace(user, FIRST);
        clock.advance(Duration.ofMinutes(1));
        assertEquals(RATE_LIMITED,
            assertThrows(VerificationException.class, () -> recovery.replace(user, NEXT)).getReason());
        clock.advance(Duration.ofMinutes(57));
        recovery.replace(user, NEXT);
        assertEquals(1, recovery.snapshot().requests());
    }

    @Test
    void codeExpiresAndIsSingleUseAndVersionBound() {
        User user = user(1L);
        var recovery = PasswordRecovery.issue(user, FIRST, clock);
        assertEquals(INVALID_CODE,
            assertThrows(VerificationException.class, () -> recovery.verify(user(2L), FIRST)).getReason());
        assertTrue(recovery.verify(user, FIRST));
        assertEquals(ALREADY_USED,
            assertThrows(VerificationException.class, () -> recovery.verify(user, FIRST)).getReason());
        var expired = PasswordRecovery.issue(user, FIRST, clock);
        clock.advance(PasswordRecovery.VALIDITY);
        assertEquals(EXPIRED,
            assertThrows(VerificationException.class, () -> expired.verify(user, FIRST)).getReason());
    }

    private User user(long version) {
        Instant created = Instant.parse("2026-12-08T00:00:00Z");
        return User.restore(new UserState(id, new Email("recovery@example.invalid"), "Test User",
            UserStatus.ACTIVE, created, created, null, null, null, null, null, version, null, null));
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-09T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
