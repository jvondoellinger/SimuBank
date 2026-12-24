package com.jvond.simubank.apis.authentication.adapters.security;

import com.jvond.simubank.apis.authentication.application.exceptionhandlers.AuthenticationExceptionHandler;
import com.jvond.simubank.apis.authentication.application.http.ClientAddress;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

class QStashWebhookSourceTest {
    private final SecurityRequestGuard guard = new SecurityRequestGuard(null, null,
            new ClientAddress("10.1.0.0/16", "CF-Connecting-IP"),
            new SecurityErrorWriter(new AuthenticationExceptionHandler()), null, "203.0.113.8/32");

    @ParameterizedTest
    @ValueSource(strings = {"/internal/users/deletions/process", "/internal/accounts/scheduled-payments/process"})
    void permitsAllowedSourcesToReachSignatureVerification(String path) {
        var exchange = exchange(path, "10.1.0.1", "203.0.113.8");
        guard.filter(exchange, candidate -> {
            candidate.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return candidate.getResponse().setComplete();
        }).block();
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/internal/users/deletions/process", "/internal/accounts/scheduled-payments/process"})
    void deniesAddressesOutsideTheListAndIgnoresUntrustedForwarding(String path) {
        for (var exchange : new MockServerWebExchange[]{
                exchange(path, "10.1.0.1", "203.0.113.9"),
                exchange(path, "198.51.100.1", "203.0.113.8")}) {
            guard.filter(exchange, ignored -> fail("A disallowed address must never reach the webhook")).block();
            assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
        }
    }

    private MockServerWebExchange exchange(String path, String peer, String client) {
        return MockServerWebExchange.from(MockServerHttpRequest.post(path)
                .remoteAddress(new InetSocketAddress(peer, 1234)).header("CF-Connecting-IP", client).build());
    }
}
