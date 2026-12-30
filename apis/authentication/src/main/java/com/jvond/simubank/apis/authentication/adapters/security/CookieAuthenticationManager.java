package com.jvond.simubank.apis.authentication.adapters.security;

import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.apis.authentication.configs.AuthenticationAdministrators;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.List;

@Component
@org.springframework.context.annotation.Primary
public final class CookieAuthenticationManager implements ReactiveAuthenticationManager {
    private final AuthenticationService authentication;
    private final AuthenticationAdministrators administrators;

    public CookieAuthenticationManager(
        AuthenticationService authentication,
        AuthenticationAdministrators administrators) {
        this.authentication = authentication;
        this.administrators = administrators;
    }

    @Override
    public Mono<Authentication> authenticate(Authentication request) {
        if (!(request.getPrincipal() instanceof CookieCredentials credentials))
            return Mono.empty();
        var verified = switch (credentials.kind()) {
            case ACCESS -> authentication.authenticate(credentials.access());
            case REFRESH -> authentication.authenticateRefresh(credentials.refresh());
            case LOGOUT -> authentication.authenticateForLogout(credentials.access(), credentials.refresh());
        };
        return verified
            .<Authentication>map(token -> UsernamePasswordAuthenticationToken.authenticated(token, null,
                administrators.contains(token.userId())
                    ? List.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_ADMIN"))
                    : List.of(new SimpleGrantedAuthority("ROLE_USER"))))
            .onErrorMap(AuthenticationException.class, SecurityAuthenticationFailure::new)
            .onErrorMap(error -> !(error instanceof SecurityAuthenticationFailure),
                error -> new SecurityAuthenticationFailure(
                    new AuthenticationException(AuthenticationException.Reason.AUTHENTICATION_UNAVAILABLE)));
    }

    record CookieCredentials(String access, String refresh, Kind kind) {
        @Override
        public String toString() {
            return "CookieCredentials[redacted]";
        }
    }

    enum Kind {
        ACCESS, REFRESH, LOGOUT
    }
}
