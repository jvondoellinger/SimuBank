package com.jvond.simubank.apis.authentication.application.services;

import com.jvond.simubank.apis.authentication.configs.AuthenticationProperties;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import com.jvond.simubank.apis.authentication.domain.ports.*;
import com.jvond.simubank.apis.authentication.domain.valueobjects.*;
import org.springframework.stereotype.Service;
import com.jvond.simubank.shared.identity.AccountIdentityLookup;
import reactor.core.publisher.Mono;
import java.time.Instant;
import java.util.*;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

@Service
public final class AuthenticationService {
    private final AuthenticationProperties properties;
    private final AuthenticationTokenCodec codec;
    private final SessionRegistry sessions;
    private final AccountIdentityLookup accounts;

    public AuthenticationService(AuthenticationProperties properties, AuthenticationTokenCodec codec,
                                 SessionRegistry sessions, AccountIdentityLookup accounts) {
        this.properties = properties;
        this.codec = codec;
        this.sessions = sessions;
        this.accounts = accounts;
    }

    public Mono<IssuedTokens> login(String email, String password) {
        if (email == null || password == null || password.length() > 1024)
            return Mono.error(new AuthenticationException(INVALID_CREDENTIALS));
        return accounts.verifyCredentials(email, password)
                .switchIfEmpty(Mono.error(new AuthenticationException(INVALID_CREDENTIALS))).flatMap(user -> {
            if (user.emailPending()) return Mono.error(new AuthenticationException(EMAIL_NOT_VERIFIED));
            if (!user.active()) return Mono.error(new AuthenticationException(ACCOUNT_UNAVAILABLE));
            long now = Instant.now().getEpochSecond();
            Session candidate = candidate(user.id(), UUID.randomUUID(), user.version(), now,
                    now + properties.maxSessionLifetime().toSeconds());
            // Check key availability before mutating the session registry.
            codec.encode(token(candidate, TokenKind.ACCESS, 1));
            return sessions.open(candidate).map(this::issue);
        });
    }

    public Mono<AuthenticationToken> authenticate(String encoded) {
        return Mono.fromCallable(() -> codec.decode(encoded, TokenKind.ACCESS))
                .flatMap(token -> verifyAccount(token).then(sessions.validate(token)).thenReturn(token));
    }

    public Mono<AuthenticationToken> authenticateRefresh(String encoded) {
        return Mono.fromCallable(() -> codec.decode(encoded, TokenKind.REFRESH))
                .flatMap(token -> verifyAccount(token).then(sessions.validate(token)).thenReturn(token));
    }

    public Mono<AuthenticationToken> authenticateForLogout(String access, String refresh) {
        return authenticate(access).onErrorResume(AuthenticationException.class, error -> {
            if (error.reason() != EXPIRED_TOKEN && error.reason() != INVALID_TOKEN && error.reason() != TOKEN_REVOKED)
                return Mono.error(error);
            return Mono.fromCallable(() -> codec.decode(refresh, TokenKind.REFRESH))
                    .flatMap(token -> sessions.validate(token).thenReturn(token));
        });
    }

    public Mono<IssuedTokens> refresh(String encoded) {
        return Mono.fromCallable(() -> codec.decode(encoded, TokenKind.REFRESH)).flatMap(token ->
                verifyAccount(token).then(Mono.defer(() -> {
                    long now = Instant.now().getEpochSecond();
                    Session replacement = candidate(token.userId(), token.sessionId(), token.accountVersion(),
                            now, token.sessionExpiresAt().getEpochSecond());
                    return sessions.rotate(token, replacement).map(this::issue);
                })));
    }

    public Mono<Void> logout(String access, String refresh) {
        return authenticateForLogout(access, refresh).flatMap(token -> sessions.revoke(token.userId(), token.sessionId()));
    }

    public Mono<Void> revoke(AuthenticationToken token, UUID sessionId) {
        return sessions.revoke(token.userId(), sessionId);
    }

    public Mono<List<SessionView>> list(AuthenticationToken token) {
        return listForUser(token, token.userId());
    }

    public Mono<Void> revokeForUser(UUID userId, UUID sessionId) {
        return sessions.revoke(userId, sessionId);
    }

    public Mono<List<SessionView>> listForUser(AuthenticationToken token, UUID userId) {
        return sessions.list(userId).map(found -> found.stream().map(session ->
                new SessionView(session.sessionId(), session.sessionNumber(), Instant.ofEpochSecond(session.startedAt()),
                        Instant.ofEpochSecond(session.refreshExpiresAt()), session.sessionId().equals(token.sessionId()))).toList());
    }

    private Mono<Void> verifyAccount(AuthenticationToken token) {
        return accounts.find(token.userId())
                .switchIfEmpty(Mono.error(new AuthenticationException(TOKEN_REVOKED)))
                .flatMap(user -> {
                    if (!user.active() || user.version() != token.accountVersion())
                        return Mono.error(new AuthenticationException(TOKEN_REVOKED));
                    return Mono.empty();
                });
    }

    private Session candidate(UUID user, UUID session, long version, long now, long deadline) {
        if (deadline <= now) throw new AuthenticationException(EXPIRED_TOKEN);
        return new Session(user, session, 0, version, now, deadline, UUID.randomUUID(),
                Math.min(deadline, now + properties.accessLifetime().toSeconds()), UUID.randomUUID(),
                Math.min(deadline, now + properties.refreshLifetime().toSeconds()), now,
                Math.min(deadline, now + properties.renewAfter().toSeconds()));
    }

    private IssuedTokens issue(Session session) {
        return new IssuedTokens(codec.encode(token(session, TokenKind.ACCESS, session.sessionNumber())),
                codec.encode(token(session, TokenKind.REFRESH, session.sessionNumber())),
                Instant.ofEpochSecond(session.accessExpiresAt()), Instant.ofEpochSecond(session.refreshExpiresAt()),
                Instant.ofEpochSecond(session.renewAt()));
    }

    private AuthenticationToken token(Session session, TokenKind kind, long number) {
        boolean access = kind == TokenKind.ACCESS;
        return new AuthenticationToken(session.userId(), session.sessionId(), number,
                access ? session.accessId() : session.refreshId(), kind, session.accountVersion(),
                Instant.ofEpochSecond(session.issuedAt()),
                Instant.ofEpochSecond(access ? session.accessExpiresAt() : session.refreshExpiresAt()),
                Instant.ofEpochSecond(session.sessionExpiresAt()));
    }

    public record SessionView(UUID sessionId, long sessionNumber, Instant startedAt, Instant expiresAt, boolean current) {}
    public record IssuedTokens(String access, String refresh, Instant accessExpiresAt, Instant refreshExpiresAt, Instant renewAt) {
        @Override public String toString() { return "IssuedTokens[redacted]"; }
    }
}
