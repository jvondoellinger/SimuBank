package com.jvond.simubank.apis.authentication.adapters.security;

import com.jvond.simubank.apis.authentication.configs.AuthenticationCookieProperties;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import org.springframework.stereotype.Component;
import static com.jvond.simubank.apis.authentication.adapters.security.CookieAuthenticationManager.*;

@Component
public final class CookieAuthenticationConverter implements ServerAuthenticationConverter {
    private final AuthenticationCookieProperties properties;

    public CookieAuthenticationConverter(AuthenticationCookieProperties properties) {
        this.properties = properties;
    }

    @Override
    public Mono<Authentication> convert(ServerWebExchange exchange) {
        String path = exchange.getRequest()
            .getPath()
            .pathWithinApplication()
            .elements()
            .stream()
            .map(element -> element instanceof org.springframework.http.server.PathContainer.PathSegment segment
                ? segment.valueToMatch()
                : element.value())
            .collect(java.util.stream.Collectors.joining());
        Kind kind = Kind.ACCESS;
        if (exchange.getRequest().getMethod() == HttpMethod.POST) {
            if (path.equals("/api/authentication/refresh"))
                kind = Kind.REFRESH;
            if (path.equals("/api/authentication/logout"))
                kind = Kind.LOGOUT;
        }
        return Mono.just(UsernamePasswordAuthenticationToken.unauthenticated(new CookieCredentials(
            read(exchange, properties.accessCookie()), read(exchange, properties.refreshCookie()), kind), null));
    }

    private String read(ServerWebExchange exchange, String name) {
        var cookies = exchange.getRequest().getCookies().get(name);
        return cookies == null || cookies.size() != 1 ? null : cookies.getFirst().getValue();
    }
}
