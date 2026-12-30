package com.jvond.simubank.apis.users.domain.entities;

import com.jvond.simubank.apis.users.domain.exceptions.VerificationException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static com.jvond.simubank.apis.users.domain.exceptions.VerificationException.Reason.*;

class EmailVerificationTest {
    private final MutableClock clock = new MutableClock();
    private final Email email = new Email("user@example.com");
    private final String digest = "a".repeat(64);

    private EmailVerification issue() {
        return EmailVerification.issue(UUID.randomUUID(), email, digest, clock);
    }

    @Test
    void acceptedCodeCanOnlyBeUsedOnce() {
        var token = issue();
        assertTrue(token.verify(email, digest));
        assertEquals(ALREADY_USED,
            assertThrows(VerificationException.class, () -> token.verify(email, digest)).getReason());
    }

    @Test
    void codeExpiresAtExactDeadline() {
        var token = issue();
        clock.advance(EmailVerification.VALIDITY);
        assertEquals(EXPIRED,
            assertThrows(VerificationException.class, () -> token.verify(email, digest)).getReason());
    }

    @Test
    void fiveIncorrectAttemptsLockTheChallengeAndResendsUntilExpiry() {
        var token = issue();
        for (int i = 0; i < 5; i++) {
            assertFalse(token.verify(email, "b".repeat(64)));
        }
        assertEquals(5, token.snapshot().failedAttempts());
        assertEquals(TOO_MANY_ATTEMPTS,
            assertThrows(VerificationException.class, () -> token.verify(email, digest)).getReason());
        clock.advance(Duration.ofMinutes(1));
        assertEquals(RATE_LIMITED,
            assertThrows(VerificationException.class, () -> token.replace(email, digest)).getReason());
        clock.advance(EmailVerification.VALIDITY);
        token.replace(email, digest);
        assertEquals(0, token.snapshot().failedAttempts());
        assertTrue(token.verify(email, digest));
    }

    @Test
    void resendWaitsOneMinuteAndReplacesOldCode() {
        var token = issue();
        assertEquals(RATE_LIMITED,
            assertThrows(VerificationException.class, () -> token.replace(email, digest)).getReason());
        clock.advance(EmailVerification.RESEND_DELAY);
        token.replace(email, "b".repeat(64));
        assertFalse(token.verify(email, digest));
        assertTrue(token.verify(email, "b".repeat(64)));
    }

    @Test
    void changedEmailCannotReusePreviousChallenge() {
        var token = issue();
        assertEquals(EMAIL_CHANGED,
            assertThrows(VerificationException.class, () -> token.verify(new Email("other@example.com"), digest))
                .getReason());
    }

    private static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-09T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        public Clock withZone(ZoneId zone) {
            return this;
        }

        public Instant instant() {
            return now;
        }
    }
}
