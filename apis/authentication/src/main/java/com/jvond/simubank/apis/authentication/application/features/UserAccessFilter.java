package com.jvond.simubank.apis.authentication.application.features;

import com.jvond.simubank.apis.authentication.adapters.redis.AuthenticationRateLimiter;
import com.jvond.simubank.apis.authentication.application.exceptionhandlers.AuthenticationExceptionHandler;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.apis.authentication.application.http.ClientAddress;
import com.jvond.simubank.apis.authentication.configs.AuthenticationCookieProperties;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import com.jvond.simubank.apis.authentication.domain.valueobjects.AuthenticationToken;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.*;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.*;
import reactor.core.publisher.*;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;


import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

@Component
public final class UserAccessFilter implements WebFilter {
    private static final Set<String> PUBLIC_POSTS = Set.of("/api/users", "/api/users/email-verifications",
            "/api/users/email-verifications/confirm", "/api/users/password-recovery",
            "/api/users/password-recovery/confirm", "/api/users/deletion/cancellation",
            "/api/users/deletion/cancellation/confirm", "/users/verify");
    private static final Set<String> OWN_POSTS = Set.of("/api/users/deletion", "/api/users/deactivate");
    private static final Set<String> OWN_PUTS = Set.of("/api/users/email", "/api/users/password");
    private final AuthenticationService authentication;
    private final AuthenticationCookieProperties settings;
    private final AuthenticationRateLimiter rateLimiter;
    private final ClientAddress clientAddress;
    private final Set<UUID> administrators;
    private final JsonMapper json = JsonMapper.builder().build();

    public UserAccessFilter(AuthenticationService authentication, AuthenticationCookieProperties settings,
                            AuthenticationRateLimiter rateLimiter, ClientAddress clientAddress,
                            @Value("${authentication.http.administrator-ids:}") String administratorIds) {
        this.authentication = authentication;
        this.settings = settings;
        this.rateLimiter = rateLimiter;
        this.clientAddress = clientAddress;
        Set<UUID> ids = new HashSet<>();
        for (String id : administratorIds.split(",")) if (!id.isBlank()) ids.add(UUID.fromString(id.strip()));
        administrators = Set.copyOf(ids);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getPath().pathWithinApplication().elements().stream()
                .map(element -> element instanceof org.springframework.http.server.PathContainer.PathSegment segment
                        ? segment.valueToMatch() : element.value())
                .collect(java.util.stream.Collectors.joining());
        HttpMethod method = exchange.getRequest().getMethod();
        if (!(path.equals("/api/users") || path.startsWith("/api/users/") || path.equals("/users/verify")))
            return chain.filter(exchange);
        if (method == HttpMethod.OPTIONS) return chain.filter(exchange);
        if (method == HttpMethod.POST && PUBLIC_POSTS.contains(path)) {
            return rateLimiter.check(path, clientAddress.resolve(exchange.getRequest())).then(Mono.defer(() -> chain.filter(exchange)))
                    .onErrorResume(AuthenticationException.class, error -> errorResponse(exchange, error));
        }
        if (method == HttpMethod.GET && (path.equals("/api/users/email-availability") || path.equals("/users/verify")))
            return chain.filter(exchange);

        var cookies = exchange.getRequest().getCookies().get(settings.accessCookie());
        String encoded = cookies != null && cookies.size() == 1 ? cookies.getFirst().getValue() : null;
        String origin = exchange.getRequest().getHeaders().getOrigin();
        if (method != HttpMethod.GET && (origin == null || !settings.allowedOrigins().contains(origin)))
            return errorResponse(exchange, new AuthenticationException(ACCESS_DENIED));
        return authentication.authenticate(encoded).flatMap(token -> {
            if (administrators.contains(token.userId())) return chain.filter(exchange);
            if (method == HttpMethod.GET && path.equals("/api/users/by-id")) {
                var values = exchange.getRequest().getQueryParams().get("id");
                if (values != null && values.size() == 1 && owns(token, values.getFirst())) return chain.filter(exchange);
            }
            if ((method == HttpMethod.POST && OWN_POSTS.contains(path)) ||
                    (method == HttpMethod.PUT && OWN_PUTS.contains(path))) {
                return ownerBody(exchange, chain, token);
            }
            return Mono.error(new AuthenticationException(ACCESS_DENIED));
        }).onErrorResume(AuthenticationException.class, error -> errorResponse(exchange, error));
    }

    private Mono<Void> ownerBody(ServerWebExchange exchange, WebFilterChain chain, AuthenticationToken token) {
        return DataBufferUtils.join(exchange.getRequest().getBody(), 16384)
                .switchIfEmpty(Mono.error(new AuthenticationException(INVALID_REQUEST))).flatMap(buffer -> {
            byte[] bytes = new byte[buffer.readableByteCount()];
            buffer.read(bytes);
            DataBufferUtils.release(buffer);
            try {
                var tree = json.readTree(bytes);
                if (tree == null || !tree.isObject() || !owns(token, tree.path("userId").asText()))
                    return Mono.error(new AuthenticationException(ACCESS_DENIED));
            } catch (RuntimeException error) {
                return Mono.error(new AuthenticationException(INVALID_REQUEST));
            }
            var request = new ServerHttpRequestDecorator(exchange.getRequest()) {
                @Override public Flux<DataBuffer> getBody() {
                    return Flux.defer(() -> Flux.just(exchange.getResponse().bufferFactory().wrap(bytes)));
                }
            };
            return chain.filter(exchange.mutate().request(request).build());
        }).onErrorMap(org.springframework.core.io.buffer.DataBufferLimitException.class,
                error -> new AuthenticationException(INVALID_REQUEST));
    }

    private boolean owns(AuthenticationToken token, String value) {
        try { return token.userId().equals(UUID.fromString(value)); }
        catch (IllegalArgumentException error) { return false; }
    }

    private Mono<Void> errorResponse(ServerWebExchange exchange, AuthenticationException error) {
        var response = new AuthenticationExceptionHandler().handle(error);
        exchange.getResponse().setStatusCode(response.getStatusCode());
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        exchange.getResponse().getHeaders().setCacheControl("no-store");
        return exchange.getResponse().writeWith(Mono.just(exchange.getResponse().bufferFactory()
                .wrap(json.writeValueAsBytes(response.getBody()))));
    }
}
