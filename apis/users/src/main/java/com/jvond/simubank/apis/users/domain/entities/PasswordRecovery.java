package com.jvond.simubank.apis.users.domain.entities;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.exceptions.VerificationException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

import static com.jvond.simubank.apis.users.domain.exceptions.VerificationException.Reason.*;

public final class PasswordRecovery {
    public static final Duration VALIDITY = Duration.ofMinutes(15);
    public static final Duration WINDOW = Duration.ofHours(1);
    public static final Duration RESEND_DELAY = Duration.ofMinutes(1);
    public static final int MAX_REQUESTS = 3;
    public static final int MAX_ATTEMPTS = 5;
    private final Clock clock;
    private PasswordRecoveryState state;

    private PasswordRecovery(PasswordRecoveryState state, Clock clock) {
        this.state = state;
        this.clock = clock;
    }

    public static PasswordRecovery issue(User user, String digest) {
        return issue(user, digest, Clock.systemUTC());
    }

    static PasswordRecovery issue(User user, String digest, Clock clock) {
        Instant now = clock.instant();
        return new PasswordRecovery(new PasswordRecoveryState(user.getId(), user.getEmail(),
            user.snapshot().version(), digest, now, 1, 0, now, now.plus(VALIDITY), null, null), clock);
    }

    public static PasswordRecovery restore(PasswordRecoveryState state) {
        return new PasswordRecovery(state, Clock.systemUTC());
    }

    public void replace(User user, String digest) {
        Instant now = clock.instant();
        boolean newWindow = !now.isBefore(state.windowStartedAt().plus(WINDOW));
        if (now.isBefore(state.requestedAt().plus(RESEND_DELAY))
            || (!newWindow && (state.requests() >= MAX_REQUESTS || state.failedAttempts() >= MAX_ATTEMPTS))) {
            throw new VerificationException(RATE_LIMITED);
        }
        state = new PasswordRecoveryState(state.userId(), user.getEmail(), user.snapshot().version(), digest,
            newWindow ? now : state.windowStartedAt(), newWindow ? 1 : state.requests() + 1,
            newWindow ? 0 : state.failedAttempts(), now, now.plus(VALIDITY), null, state.version());
    }

    public boolean verify(User user, String suppliedDigest) {
        Instant now = clock.instant();
        if (!state.userId().equals(user.getId()) || !state.email().equals(user.getEmail())
            || !Objects.equals(state.userVersion(), user.snapshot().version())) {
            throw new VerificationException(INVALID_CODE);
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
        boolean matched = MessageDigest.isEqual(state.digest().getBytes(StandardCharsets.US_ASCII),
            suppliedDigest.getBytes(StandardCharsets.US_ASCII));
        state = new PasswordRecoveryState(state.userId(), state.email(), state.userVersion(), state.digest(),
            state.windowStartedAt(), state.requests(),
            matched ? state.failedAttempts() : state.failedAttempts() + 1, state.requestedAt(), state.expiresAt(),
            matched ? now : null, state.version());
        return matched;
    }

    public PasswordRecoveryState snapshot() {
        return state;
    }
}
