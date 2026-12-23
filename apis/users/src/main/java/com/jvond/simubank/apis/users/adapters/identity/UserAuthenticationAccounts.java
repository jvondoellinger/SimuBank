package com.jvond.simubank.apis.users.adapters.identity;

import com.jvond.simubank.shared.identity.AuthenticationAccounts;
import com.jvond.simubank.shared.identity.AccountRegistrationException;
import com.jvond.simubank.apis.users.domain.exceptions.UserEmailAlreadyInUseException;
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
                                Mono.just(new Registration(user.getId(), user.getStatus().name(), false))))
                .onErrorMap(InvalidUserDataException.class, error ->
                        new AccountRegistrationException(AccountRegistrationException.Reason.INVALID_DATA, error))
                .onErrorMap(error -> isConflict(error), error ->
                        new AccountRegistrationException(AccountRegistrationException.Reason.CONFLICT, error));
    }

    @Override public Mono<Account> verifyCredentials(String email, String password) {
        return queries.handle(new FindUserByEmailQuery(email))
                .onErrorResume(InvalidUserDataException.class, error -> Mono.empty())
                .map(Optional::of).defaultIfEmpty(Optional.empty())
                .flatMap(found -> {
                    if (found.isEmpty()) {
                        return Mono.using(password::toCharArray, passwords::hash, raw -> Arrays.fill(raw, (char) 0))
                                .then(Mono.empty());
                    }
                    User user = found.orElseThrow();
                    return verifyPassword(user, password).filter(Boolean::booleanValue).map(accepted -> account(user));
                });
    }

    private boolean isConflict(Throwable error) {
        for (int depth = 0; error != null && depth < 20; depth++, error = error.getCause()) {
            if (error instanceof UserEmailAlreadyInUseException ||
                    error instanceof org.springframework.dao.OptimisticLockingFailureException) return true;
            if (error instanceof io.r2dbc.spi.R2dbcException sql && "23505".equals(sql.getSqlState())) return true;
        }
        return false;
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
