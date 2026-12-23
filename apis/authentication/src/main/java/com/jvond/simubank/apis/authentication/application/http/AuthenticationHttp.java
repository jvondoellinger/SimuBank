package com.jvond.simubank.apis.authentication.application.http;

import com.jvond.simubank.apis.authentication.application.services.AuthenticationService.IssuedTokens;
import com.jvond.simubank.apis.authentication.configs.AuthenticationCookieProperties;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import java.time.*;

@Component
public final class AuthenticationHttp {
    private final AuthenticationCookieProperties settings;
    public AuthenticationHttp(AuthenticationCookieProperties settings) {
        this.settings = settings;
    }
    public String access(ServerWebExchange exchange) { return read(exchange, settings.accessCookie()); }
    public String refresh(ServerWebExchange exchange) { return read(exchange, settings.refreshCookie()); }

    private String read(ServerWebExchange exchange, String name) {
        var cookies = exchange.getRequest().getCookies().get(name);
        if (cookies == null || cookies.size() != 1) return null;
        return cookies.getFirst().getValue();
    }

    public ResponseEntity<TokenTiming> response(ServerWebExchange exchange, IssuedTokens tokens) {
        set(exchange, settings.accessCookie(), tokens.access(), Duration.between(Instant.now(), tokens.accessExpiresAt()));
        set(exchange, settings.refreshCookie(), tokens.refresh(), Duration.between(Instant.now(), tokens.refreshExpiresAt()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new TokenTiming(tokens.accessExpiresAt(), tokens.refreshExpiresAt(), tokens.renewAt()));
    }

    public void clear(ServerWebExchange exchange) {
        set(exchange, settings.accessCookie(), "", Duration.ZERO);
        set(exchange, settings.refreshCookie(), "", Duration.ZERO);
    }

    private void set(ServerWebExchange exchange, String name, String value, Duration expiry) {
        exchange.getResponse().addCookie(ResponseCookie.from(name, value).httpOnly(true).secure(settings.secure())
                .sameSite(settings.sameSite()).path("/").maxAge(expiry.isNegative() ? Duration.ZERO : expiry).build());
    }


    public record TokenTiming(Instant accessExpiresAt, Instant refreshExpiresAt, Instant renewAt) {}
}
