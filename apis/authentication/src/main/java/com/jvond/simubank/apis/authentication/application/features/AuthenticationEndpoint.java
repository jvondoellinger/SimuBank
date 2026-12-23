package com.jvond.simubank.apis.authentication.application.features;
import com.jvond.simubank.apis.authentication.adapters.redis.AuthenticationRateLimiter;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService.*;
import com.jvond.simubank.apis.authentication.configs.AuthenticationCookieProperties;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import java.time.*;
import java.util.*;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

@RestController
@RequestMapping("/api/authentication")
public final class AuthenticationEndpoint {
    private final AuthenticationService authentication;
    private final AuthenticationCookieProperties settings;
    private final AuthenticationRateLimiter rateLimiter;
    public AuthenticationEndpoint(AuthenticationService authentication, AuthenticationCookieProperties settings, AuthenticationRateLimiter rateLimiter) {
        this.authentication = authentication; this.settings = settings; this.rateLimiter = rateLimiter;
    }

    @PostMapping("/register")
    public Mono<ResponseEntity<Registration>> register(@RequestBody RegistrationRequest request, ServerWebExchange exchange) {
        return check(exchange, "register").then(authentication.register(request.email(), request.displayName(), request.password()))
                .map(result -> ResponseEntity.status(201).body(result));
    }

    @PostMapping("/login")
    public Mono<ResponseEntity<TokenTiming>> login(@RequestBody LoginRequest request, ServerWebExchange exchange) {
        return check(exchange, "login").then(authentication.login(request.email(), request.password()))
                .map(tokens -> response(exchange, tokens));
    }

    @PostMapping("/refresh")
    public Mono<ResponseEntity<TokenTiming>> refresh(ServerWebExchange exchange) {
        return check(exchange, "refresh").then(authentication.refresh(read(exchange, settings.refreshCookie())))
                .map(tokens -> response(exchange, tokens));
    }

    @GetMapping("/sessions")
    public Mono<ResponseEntity<List<SessionView>>> sessions(ServerWebExchange exchange) {
        return authentication.authenticate(read(exchange, settings.accessCookie())).flatMap(authentication::list)
                .map(list -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(list));
    }

    @DeleteMapping("/sessions/{id}")
    public Mono<ResponseEntity<Void>> revoke(@PathVariable UUID id, ServerWebExchange exchange) {
        return check(exchange, "revoke").then(authentication.authenticate(read(exchange, settings.accessCookie())))
                .flatMap(token -> authentication.revoke(token, id).then(Mono.fromSupplier(() -> {
                    if (token.sessionId().equals(id)) clear(exchange);
                    return ResponseEntity.noContent().<Void>build();
                })));
    }

    @PostMapping("/logout")
    public Mono<ResponseEntity<Void>> logout(ServerWebExchange exchange) {
        return check(exchange, "logout").then(authentication.authenticate(read(exchange, settings.accessCookie())))
                .flatMap(authentication::logout).then(Mono.fromSupplier(() -> {
                    clear(exchange);
                    return ResponseEntity.noContent().<Void>build();
                }));
    }

    private Mono<Void> check(ServerWebExchange exchange, String operation) {
        String origin = exchange.getRequest().getHeaders().getOrigin();
        if (origin == null || !settings.allowedOrigins().contains(origin))
            return Mono.error(new AuthenticationException(ACCESS_DENIED));
        var remote = exchange.getRequest().getRemoteAddress();
        String address = remote == null ? "unknown" : remote.getAddress().getHostAddress();
        return rateLimiter.check(operation, address);
    }

    private String read(ServerWebExchange exchange, String name) {
        var cookies = exchange.getRequest().getCookies().get(name);
        if (cookies == null || cookies.size() != 1) return null;
        return cookies.getFirst().getValue();
    }

    private ResponseEntity<TokenTiming> response(ServerWebExchange exchange, IssuedTokens tokens) {
        set(exchange, settings.accessCookie(), tokens.access(), Duration.between(Instant.now(), tokens.accessExpiresAt()));
        set(exchange, settings.refreshCookie(), tokens.refresh(), Duration.between(Instant.now(), tokens.refreshExpiresAt()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new TokenTiming(tokens.accessExpiresAt(), tokens.refreshExpiresAt(), tokens.renewAt()));
    }

    private void clear(ServerWebExchange exchange) {
        set(exchange, settings.accessCookie(), "", Duration.ZERO);
        set(exchange, settings.refreshCookie(), "", Duration.ZERO);
    }

    private void set(ServerWebExchange exchange, String name, String value, Duration expiry) {
        exchange.getResponse().addCookie(ResponseCookie.from(name, value).httpOnly(true).secure(settings.secure())
                .sameSite(settings.sameSite()).path("/").maxAge(expiry.isNegative() ? Duration.ZERO : expiry).build());
    }

    public record LoginRequest(String email, String password) {
        @Override public String toString() { return "LoginRequest[redacted]"; }
    }
    public record RegistrationRequest(String email, String displayName, String password) {
        @Override public String toString() { return "RegistrationRequest[redacted]"; }
    }
    public record TokenTiming(Instant accessExpiresAt, Instant refreshExpiresAt, Instant renewAt) {}
}
