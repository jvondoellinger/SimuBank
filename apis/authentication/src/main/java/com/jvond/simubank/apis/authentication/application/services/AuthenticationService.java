package com.jvond.simubank.apis.authentication.application.services;

import com.jvond.simubank.apis.authentication.configs.AuthenticationProperties;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import com.jvond.simubank.apis.authentication.domain.ports.*;
import com.jvond.simubank.apis.authentication.domain.valueobjects.*;
import com.jvond.simubank.apis.users.application.dispatch.*;
import com.jvond.simubank.apis.users.application.features.createuser.CreateUserCommand;
import com.jvond.simubank.apis.users.application.features.finduserbyemail.FindUserByEmailQuery;
import com.jvond.simubank.apis.users.application.features.getuser.GetUserQuery;
import com.jvond.simubank.apis.users.application.features.requestverification.RequestVerificationCommand;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.shared.passwords.PasswordHasher;
import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import java.time.Instant;
import java.util.*;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

@Service
public final class AuthenticationService {
    private final AuthenticationProperties properties;
    private final AuthenticationTokenCodec codec;
    private final SessionRegistry sessions;
    private final UserCommandDispatcher commands;
    private final UserQueryDispatcher queries;
    private final PasswordHasher passwords;

    public AuthenticationService(AuthenticationProperties properties, AuthenticationTokenCodec codec,
                                 SessionRegistry sessions, UserCommandDispatcher commands,
                                 UserQueryDispatcher queries, PasswordHasher passwords) {
        this.properties = properties;
        this.codec = codec;
        this.sessions = sessions;
        this.commands = commands;
        this.queries = queries;
        this.passwords = passwords;
    }

    public Mono<Registration> register(String email, String displayName, String password) {
        return commands.handle(new CreateUserCommand(email, displayName, password)).flatMap(user ->
                commands.handle(new RequestVerificationCommand(user.getId()))
                        .map(expiry -> new Registration(user.getId(), user.getStatus().name(), true))
                        .onErrorResume(EmailDeliveryException.class, error ->
                                Mono.just(new Registration(user.getId(), user.getStatus().name(), false))));
    }

    public Mono<IssuedTokens> login(String email, String password) {
        if (email == null || password == null || password.length() > 1024)
            return Mono.error(new AuthenticationException(INVALID_CREDENTIALS));
        return queries.handle(new FindUserByEmailQuery(email))
                .onErrorResume(InvalidUserDataException.class, error -> Mono.empty())
                .flatMap(user -> verifyPassword(user, password).flatMap(matches -> {
                    if (!matches) return Mono.error(new AuthenticationException(INVALID_CREDENTIALS));
                    if (user.getStatus() == UserStatus.PENDING) return Mono.error(new AuthenticationException(EMAIL_NOT_VERIFIED));
                    if (!user.canAccess()) return Mono.error(new AuthenticationException(ACCOUNT_UNAVAILABLE));
                    long now = Instant.now().getEpochSecond();
                    Session candidate = candidate(user.getId(), UUID.randomUUID(), user.snapshot().version(), now,
                            now + properties.maxSessionLifetime().toSeconds());
                    // Check key availability before mutating the session registry.
                    codec.encode(token(candidate, TokenKind.ACCESS, 1));
                    return sessions.open(candidate).map(this::issue);
                }))
                .switchIfEmpty(Mono.defer(() -> Mono.using(password::toCharArray, passwords::hash,
                                raw -> Arrays.fill(raw, (char) 0))
                        .then(Mono.error(new AuthenticationException(INVALID_CREDENTIALS)))));
    }

    private Mono<Boolean> verifyPassword(User user, String password) {
        return Mono.using(password::toCharArray,
                raw -> user.getPasswordHash().map(hash -> passwords.matches(raw, hash.value()))
                        .orElseGet(() -> passwords.hash(raw).thenReturn(false)),
                raw -> Arrays.fill(raw, (char) 0));
    }

    public Mono<AuthenticationToken> authenticate(String encoded) {
        return Mono.fromCallable(() -> codec.decode(encoded, TokenKind.ACCESS))
                .flatMap(token -> verifyAccount(token).then(sessions.validate(token)).thenReturn(token));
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

    public Mono<Void> logout(AuthenticationToken token) {
        return sessions.revoke(token.userId(), token.sessionId());
    }

    public Mono<Void> revoke(AuthenticationToken token, UUID sessionId) {
        return sessions.revoke(token.userId(), sessionId);
    }

    public Mono<List<SessionView>> list(AuthenticationToken token) {
        return sessions.list(token.userId()).map(found -> found.stream().map(session ->
                new SessionView(session.sessionId(), session.sessionNumber(), Instant.ofEpochSecond(session.startedAt()),
                        Instant.ofEpochSecond(session.refreshExpiresAt()), session.sessionId().equals(token.sessionId()))).toList());
    }

    private Mono<Void> verifyAccount(AuthenticationToken token) {
        return queries.handle(new GetUserQuery(token.userId()))
                .switchIfEmpty(Mono.error(new AuthenticationException(TOKEN_REVOKED)))
                .flatMap(user -> {
                    if (!user.canAccess() || user.snapshot().version() != token.accountVersion())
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

    public record Registration(UUID userId, String status, boolean verificationRequested) {}
    public record SessionView(UUID sessionId, long sessionNumber, Instant startedAt, Instant expiresAt, boolean current) {}
    public record IssuedTokens(String access, String refresh, Instant accessExpiresAt, Instant refreshExpiresAt, Instant renewAt) {
        @Override public String toString() { return "IssuedTokens[redacted]"; }
    }
}
