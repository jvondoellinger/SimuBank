package com.jvond.simubank.apis.authentication.adapters.security;

import com.jvond.simubank.apis.authentication.domain.valueobjects.AuthenticationToken;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class SecurityContextActor implements CurrentActor {
    @Override
    public Mono<Actor> current() {
        return ReactiveSecurityContextHolder.getContext()
            .flatMap(context -> Mono.justOrEmpty(context.getAuthentication()))
            .filter(Authentication::isAuthenticated)
            .filter(authentication -> authentication.getPrincipal() instanceof AuthenticationToken)
            .map(authentication -> new Actor(((AuthenticationToken) authentication.getPrincipal()).userId(),
                authentication.getAuthorities()
                    .stream()
                    .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()))));
    }
}
