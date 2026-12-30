package com.jvond.simubank.apis.users.domain.entities;

import com.jvond.simubank.apis.users.domain.exceptions.VerificationException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import static com.jvond.simubank.apis.users.domain.exceptions.VerificationException.Reason.*;

public final class EmailVerification {
    public static final Duration VALIDITY = Duration.ofMinutes(15);
    public static final Duration RESEND_DELAY = Duration.ofMinutes(1);
    public static final int MAX_ATTEMPTS = 5;
    private final Clock clock;
    private EmailVerificationState state;

    private EmailVerification(EmailVerificationState state, Clock clock) {
        this.state = state;
        this.clock = clock;
    }

    public static EmailVerification issue(UUID userId, Email email, String digest) {
        return issue(userId, email, digest, Clock.systemUTC());
    }

    static EmailVerification issue(UUID userId, Email email, String digest, Clock clock) {
        Instant now = clock.instant();
        return new EmailVerification(
            new EmailVerificationState(userId, email, digest, now, now.plus(VALIDITY), 0, null, null), clock);
    }

    public static EmailVerification restore(EmailVerificationState state) {
        return new EmailVerification(state, Clock.systemUTC());
    }

    public void replace(Email email, String digest) {
        Instant now = clock.instant();
        if (now.isBefore(state.requestedAt().plus(RESEND_DELAY))
            || (state.failedAttempts() >= MAX_ATTEMPTS && now.isBefore(state.expiresAt()))) {
            throw new VerificationException(RATE_LIMITED);
        }
        state = new EmailVerificationState(state.userId(), email, digest, now, now.plus(VALIDITY), 0, null,
            state.version());
    }

    public boolean verify(Email currentEmail, String suppliedDigest) {
        Instant now = clock.instant();
        if (!state.email().equals(currentEmail)) {
            throw new VerificationException(EMAIL_CHANGED);
        }
        if (state.consumedAt() != null) {
            throw new VerificationException(ALREADY_USED);
        }
        if (!now.isBefore(state.expiresAt())) {
            throw new VerificationException(EXPIRED);
        }
        if (state.failedAttempts() >= MAX_ATTEMPTS) {
            throw new VerificationException(TOO_MANY_ATTEMPTS);
        }
        boolean matches = MessageDigest.isEqual(state.digest().getBytes(StandardCharsets.US_ASCII),
            suppliedDigest.getBytes(StandardCharsets.US_ASCII));
        state = new EmailVerificationState(state.userId(), state.email(), state.digest(), state.requestedAt(),
            state.expiresAt(), matches ? state.failedAttempts() : state.failedAttempts() + 1, matches ? now : null,
            state.version());
        return matches;
    }

    public EmailVerificationState snapshot() {
        return state;
    }
}
