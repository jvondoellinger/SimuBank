package com.jvond.simubank.apis.authentication.application.features;

import com.jvond.simubank.apis.authentication.adapters.redis.AuthenticationRateLimiter;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.apis.authentication.configs.AuthenticationCookieProperties;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import com.jvond.simubank.apis.authentication.domain.valueobjects.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.*;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;
import java.net.URI;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

class UserAccessFilterTest {
    private static final String COOKIE = "__Host-simubank-access";
    private final AuthenticationService authentication = mock(AuthenticationService.class);
    private final AuthenticationRateLimiter limiter = mock(AuthenticationRateLimiter.class);
    private final UUID owner = UUID.randomUUID();
    private final Instant now = Instant.now();
    private final AuthenticationToken token = new AuthenticationToken(owner, UUID.randomUUID(), 1, UUID.randomUUID(),
            TokenKind.ACCESS, 1, now, now.plusSeconds(60), now.plusSeconds(600));
    private final AuthenticationCookieProperties properties = new AuthenticationCookieProperties(COOKIE,
            "__Host-simubank-refresh", true, "Lax", List.of("https://test.example"), 20, Duration.ofMinutes(1));
    private final UserAccessFilter filter = new UserAccessFilter(authentication, properties, limiter, new com.jvond.simubank.apis.authentication.application.http.ClientAddress("", "CF-Connecting-IP"), new com.jvond.simubank.apis.authentication.configs.AuthenticationAdministrators(""));

    @Test void protectedPathRejectsMissingTokenEvenWhenPathIsEncoded() {
        when(authentication.authenticate(null)).thenReturn(Mono.error(new AuthenticationException(INVALID_TOKEN)));
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.method(HttpMethod.GET, URI.create("/api/%75sers/by-id?id=" + owner)));
        filter.filter(exchange, current -> Mono.error(new AssertionError("Unauthenticated request reached endpoint"))).block();
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test void ownerMayReadOwnRecordButNotAnotherUser() {
        when(authentication.authenticate("valid")).thenReturn(Mono.just(token));
        AtomicBoolean reached = new AtomicBoolean();
        var own = MockServerWebExchange.from(MockServerHttpRequest.get("/api/users/by-id?id=" + owner)
                .cookie(new HttpCookie(COOKIE, "valid")));
        filter.filter(own, current -> { reached.set(true); return Mono.empty(); }).block();
        assertTrue(reached.get());

        var another = MockServerWebExchange.from(MockServerHttpRequest.get("/api/users/by-id?id=" + UUID.randomUUID())
                .cookie(new HttpCookie(COOKIE, "valid")));
        filter.filter(another, current -> Mono.error(new AssertionError("Another user's record was accessible"))).block();
        assertEquals(HttpStatus.FORBIDDEN, another.getResponse().getStatusCode());
    }

    @Test void mutationRequiresOriginAndOwner() {
        when(authentication.authenticate("valid")).thenReturn(Mono.just(token));
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.put("/api/users/password")
                .cookie(new HttpCookie(COOKIE, "valid"))
                .header("Origin", "https://test.example")
                .body("{\"userId\":\"" + UUID.randomUUID() + "\"}"));
        filter.filter(exchange, current -> Mono.error(new AssertionError("Another user's mutation was accessible"))).block();
        assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
        var noOrigin = MockServerWebExchange.from(MockServerHttpRequest.put("/api/users/password")
                .cookie(new HttpCookie(COOKIE, "valid")).body("{\"userId\":\"" + owner + "\"}"));
        filter.filter(noOrigin, current -> Mono.error(new AssertionError("Missing origin was accepted"))).block();
        assertEquals(HttpStatus.FORBIDDEN, noOrigin.getResponse().getStatusCode());
    }
}
