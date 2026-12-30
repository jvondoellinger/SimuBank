package com.jvond.simubank.apis.authentication.adapters.security;

import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import com.jvond.simubank.shared.identity.AccountIdentityLookup;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.List;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

@Component
public final class PasswordAuthenticationManager implements ReactiveAuthenticationManager {
    private final AccountIdentityLookup accounts;

    public PasswordAuthenticationManager(AccountIdentityLookup accounts) {
        this.accounts = accounts;
    }

    @Override
    public Mono<Authentication> authenticate(Authentication request) {
        if (!(request.getCredentials() instanceof String password) || request.getName().isBlank()
            || password.length() > 1024)
            return Mono.error(new SecurityAuthenticationFailure(new AuthenticationException(INVALID_CREDENTIALS)));
        return accounts.verifyCredentials(request.getName(), password)
            .switchIfEmpty(
                Mono.error(new SecurityAuthenticationFailure(new AuthenticationException(INVALID_CREDENTIALS))))
            .flatMap(account -> {
                if (account.emailPending())
                    return Mono
                        .error(new SecurityAuthenticationFailure(new AuthenticationException(EMAIL_NOT_VERIFIED)));
                if (!account.active())
                    return Mono.error(
                        new SecurityAuthenticationFailure(new AuthenticationException(ACCOUNT_UNAVAILABLE)));
                return Mono.just(UsernamePasswordAuthenticationToken.authenticated(account, null, List.of()));
            });
    }
}
