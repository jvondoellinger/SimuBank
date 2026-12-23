package com.jvond.simubank.apis.authentication.adapters.users;

import com.jvond.simubank.apis.authentication.domain.ports.AuthenticationAccounts;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import com.jvond.simubank.apis.users.application.dispatch.*;
import com.jvond.simubank.apis.users.application.features.createuser.CreateUserCommand;
import com.jvond.simubank.apis.users.application.features.finduserbyemail.FindUserByEmailQuery;
import com.jvond.simubank.apis.users.application.features.getuser.GetUserQuery;
import com.jvond.simubank.apis.users.application.features.requestverification.RequestVerificationCommand;
import com.jvond.simubank.apis.users.domain.aggregates.*;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import com.jvond.simubank.shared.passwords.PasswordHasher;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.*;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

@Component
public final class UserAuthenticationAccounts implements AuthenticationAccounts {
    private final UserCommandDispatcher commands;
    private final UserQueryDispatcher queries;
    private final PasswordHasher passwords;

    public UserAuthenticationAccounts(UserCommandDispatcher commands, UserQueryDispatcher queries, PasswordHasher passwords) {
        this.commands = commands;
        this.queries = queries;
        this.passwords = passwords;
    }

    @Override public Mono<Registration> register(String email, String displayName, String password) {
        return commands.handle(new CreateUserCommand(email, displayName, password)).flatMap(user ->
                commands.handle(new RequestVerificationCommand(user.getId()))
                        .map(expiry -> new Registration(user.getId(), user.getStatus().name(), true))
                        .onErrorResume(EmailDeliveryException.class, error ->
                                Mono.just(new Registration(user.getId(), user.getStatus().name(), false))));
    }

    @Override public Mono<Account> verifyCredentials(String email, String password) {
        return queries.handle(new FindUserByEmailQuery(email))
                .onErrorResume(InvalidUserDataException.class, error -> Mono.empty())
                .flatMap(user -> verifyPassword(user, password).flatMap(matches -> matches
                        ? Mono.just(account(user)) : Mono.error(new AuthenticationException(INVALID_CREDENTIALS))))
                .switchIfEmpty(Mono.defer(() -> Mono.using(password::toCharArray, passwords::hash,
                                raw -> Arrays.fill(raw, (char) 0))
                        .then(Mono.error(new AuthenticationException(INVALID_CREDENTIALS)))));
    }

    @Override public Mono<Account> find(UUID userId) {
        return queries.handle(new GetUserQuery(userId)).map(this::account);
    }

    private Account account(User user) {
        return new Account(user.getId(), user.snapshot().version(), user.canAccess(), user.getStatus() == UserStatus.PENDING);
    }

    private Mono<Boolean> verifyPassword(User user, String password) {
        return Mono.using(password::toCharArray,
                raw -> user.getPasswordHash().map(hash -> passwords.matches(raw, hash.value()))
                        .orElseGet(() -> passwords.hash(raw).thenReturn(false)),
                raw -> Arrays.fill(raw, (char) 0));
    }
}
