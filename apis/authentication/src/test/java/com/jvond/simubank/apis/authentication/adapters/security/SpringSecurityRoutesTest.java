package com.jvond.simubank.apis.authentication.adapters.security;

import com.jvond.simubank.apis.authentication.adapters.redis.AuthenticationRateLimiter;
import com.jvond.simubank.apis.authentication.application.exceptionhandlers.AuthenticationExceptionHandler;
import com.jvond.simubank.apis.authentication.application.http.ClientAddress;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.apis.authentication.configs.*;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import com.jvond.simubank.apis.authentication.domain.valueobjects.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.config.EnableWebFlux;
import reactor.core.publisher.Mono;
import java.time.*;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

@SpringJUnitConfig(SpringSecurityRoutesTest.Config.class)
class SpringSecurityRoutesTest {
    private static final String ACCESS = "__Host-simubank-access";
    private static final String REFRESH = "__Host-simubank-refresh";
    private static final String ORIGIN = "https://test.example";
    private static final UUID ADMIN = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();
    @Autowired
    ApplicationContext context;
    @Autowired
    AuthenticationService authentication;
    @Autowired
    AuthenticationRateLimiter limiter;
    private WebTestClient http;

    @BeforeEach
    void prepare() {
        reset(authentication, limiter);
        when(limiter.check(anyString(), anyString())).thenReturn(Mono.empty());
        when(authentication.authenticate(null)).thenReturn(Mono.error(new AuthenticationException(INVALID_TOKEN)));
        when(authentication.authenticate("valid")).thenReturn(Mono.just(token(USER, TokenKind.ACCESS)));
        when(authentication.authenticate("admin")).thenReturn(Mono.just(token(ADMIN, TokenKind.ACCESS)));
        when(authentication.authenticate("expired"))
            .thenReturn(Mono.error(new AuthenticationException(EXPIRED_TOKEN)));
        when(authentication.authenticateRefresh(null))
            .thenReturn(Mono.error(new AuthenticationException(INVALID_TOKEN)));
        when(authentication.authenticateRefresh("refresh")).thenReturn(Mono.just(token(USER, TokenKind.REFRESH)));
        http = WebTestClient.bindToApplicationContext(context)
            .apply(springSecurity())
            .configureClient()
            .baseUrl("https://api.test.example")
            .build();
    }

    @Test
    void onlyExplicitPublicFlowsBypassAuthentication() {
        for (String route : List.of("/api/authentication/login", "/api/users/register")) {
            http.post().uri(route).header("Origin", ORIGIN).exchange().expectStatus().isOk();
        }
        for (String route : List.of("/api/users/email-verifications", "/api/users/email-verifications/confirm",
            "/api/users/password-recovery", "/api/users/password-recovery/confirm",
            "/api/users/deletion/cancellation", "/api/users/deletion/cancellation/confirm")) {
            http.post().uri(route).exchange().expectStatus().isOk();
        }
        http.get()
            .uri("/api/users/by-id")
            .exchange()
            .expectStatus()
            .isUnauthorized()
            .expectBody()
            .jsonPath("$.code")
            .isEqualTo("INVALID_TOKEN");
        http.get().uri("/api/future-module/data").exchange().expectStatus().isUnauthorized();
        http.post()
            .uri("/internal/payments/stripe/webhook")
            .bodyValue("{}")
            .exchange()
            .expectStatus()
            .isForbidden();
        http.post().uri("/api/users").header("Origin", ORIGIN).exchange().expectStatus().isUnauthorized();
        http.get().uri("/api/users/email-availability").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void validatesCookieAndUsesSpringSecurityRoleAuthorization() {
        http.get().uri("/api/users/by-id").cookie(ACCESS, "valid").exchange().expectStatus().isOk();
        http.get()
            .uri("/api/users/by-id")
            .cookie(ACCESS, "expired")
            .exchange()
            .expectStatus()
            .isUnauthorized()
            .expectBody()
            .jsonPath("$.code")
            .isEqualTo("EXPIRED_TOKEN");
        http.get().uri("/api/users/by-email").cookie(ACCESS, "valid").exchange().expectStatus().isForbidden();
        http.get().uri("/api/users/by-email").cookie(ACCESS, "admin").exchange().expectStatus().isOk();
        http.put().uri("/api/users/password").cookie(ACCESS, "valid").exchange().expectStatus().isForbidden();
        http.put()
            .uri("/api/users/password")
            .header("Origin", ORIGIN)
            .cookie(ACCESS, "valid")
            .exchange()
            .expectStatus()
            .isOk();
    }

    @Test
    void refreshIsAuthenticatedByItsOwnCookie() {
        http.post()
            .uri("/api/authentication/refresh")
            .header("Origin", ORIGIN)
            .cookie(ACCESS, "valid")
            .exchange()
            .expectStatus()
            .isUnauthorized();
        http.post()
            .uri("/api/authentication/refresh")
            .header("Origin", ORIGIN)
            .cookie(REFRESH, "refresh")
            .exchange()
            .expectStatus()
            .isOk();
        http.get().uri("/api/users/by-id").cookie(REFRESH, "refresh").exchange().expectStatus().isUnauthorized();
    }

    private AuthenticationToken token(UUID user, TokenKind kind) {
        Instant now = Instant.now();
        return new AuthenticationToken(user, UUID.randomUUID(), 1, UUID.randomUUID(), kind, 1, now,
            now.plusSeconds(60), now.plusSeconds(600));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebFlux
    @Import({AuthenticationSecurityConfiguration.class, AuthenticationCorsConfiguration.class,
            CookieAuthenticationManager.class, CookieAuthenticationConverter.class, SecurityRequestGuard.class,
            SecurityErrorWriter.class, StripeWebhookGuard.class, AuthenticationExceptionHandler.class,
            Probe.class})
    static class Config {
        @Bean
        AuthenticationService authentication() {
            return mock(AuthenticationService.class);
        }

        @Bean
        AuthenticationRateLimiter limiter() {
            return mock(AuthenticationRateLimiter.class);
        }

        @Bean
        AuthenticationAdministrators administrators() {
            return new AuthenticationAdministrators(ADMIN.toString());
        }

        @Bean
        StripeWebhookVerifier stripeWebhookVerifier() {
            return new StripeWebhookVerifier("", "", "", Duration.ofMinutes(5));
        }

        @Bean
        ClientAddress addresses() {
            return new ClientAddress("", "CF-Connecting-IP");
        }

        @Bean
        AuthenticationCookieProperties properties() {
            return new AuthenticationCookieProperties(ACCESS, REFRESH, true, "Lax", List.of(ORIGIN), 20,
                Duration.ofMinutes(1));
        }
    }

    @RestController
    static class Probe {
        @RequestMapping(path = {"/api/authentication/login", "/api/users/register",
                "/api/users/email-verifications", "/api/users/email-verifications/confirm",
                "/api/users/password-recovery", "/api/users/password-recovery/confirm",
                "/api/users/deletion/cancellation", "/api/users/deletion/cancellation/confirm", "/api/users",
                "/api/users/by-id", "/api/users/by-email", "/api/users/email-availability", "/api/users/password",
                "/api/authentication/refresh", "/api/future-module/data"})
        String execute() {
            return "ok";
        }
    }
}
