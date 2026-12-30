package com.jvond.simubank.apis.users.adapters.identity;

import com.jvond.simubank.shared.identity.AccountIdentityLookup;
import com.jvond.simubank.shared.identity.VerifiedContactLookup;
import com.jvond.simubank.apis.users.application.dispatch.UserQueryDispatcher;
import com.jvond.simubank.apis.users.application.features.finduserbyemail.FindUserByEmailQuery;
import com.jvond.simubank.apis.users.application.features.getuser.GetUserQuery;
import com.jvond.simubank.apis.users.domain.aggregates.*;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.shared.passwords.PasswordHasher;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.*;

@Component
public final class UserIdentityLookup implements AccountIdentityLookup, VerifiedContactLookup {
    private final UserQueryDispatcher queries;
    private final PasswordHasher passwords;

    public UserIdentityLookup(UserQueryDispatcher queries, PasswordHasher passwords) {
        this.queries = queries;
        this.passwords = passwords;
    }

    @Override
    public Mono<Account> verifyCredentials(String email, String password) {
        return queries.handle(new FindUserByEmailQuery(email))
            .onErrorResume(InvalidUserDataException.class, error -> Mono.empty())
            .map(Optional::of)
            .defaultIfEmpty(Optional.empty())
            .flatMap(found -> {
                if (found.isEmpty()) {
                    return Mono.using(password::toCharArray, passwords::hash, raw -> Arrays.fill(raw, (char) 0))
                        .then(Mono.empty());
                }
                User user = found.orElseThrow();
                return verifyPassword(user, password).filter(Boolean::booleanValue).map(accepted -> account(user));
            });
    }

    @Override
    public Mono<Account> find(UUID userId) {
        return queries.handle(new GetUserQuery(userId)).map(this::account);
    }

    @Override
    public Mono<Contact> findVerifiedContact(UUID userId) {
        return queries.handle(new GetUserQuery(userId))
            .filter(User::canAccess)
            .map(user -> new Contact(user.getEmail().value(), user.snapshot().version()));
    }

    private Account account(User user) {
        return new Account(user.getId(), user.snapshot().version(), user.canAccess(),
            user.getStatus() == UserStatus.PENDING);
    }

    private Mono<Boolean> verifyPassword(User user, String password) {
        return Mono.using(password::toCharArray,
            raw -> user.getPasswordHash()
                .map(hash -> passwords.matches(raw, hash.value()))
                .orElseGet(() -> passwords.hash(raw).thenReturn(false)),
            raw -> Arrays.fill(raw, (char) 0));
    }
}
