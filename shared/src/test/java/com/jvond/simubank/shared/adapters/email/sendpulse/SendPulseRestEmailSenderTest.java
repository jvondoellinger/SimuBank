package com.jvond.simubank.shared.adapters.email.sendpulse;

import com.jvond.simubank.shared.email.EmailMessage;
import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SendPulseRestEmailSenderTest {
    @Test
    void refreshesRejectedTokenWithoutRetryingDeliveryAcceptedByProvider() throws Exception {
        var json = JsonMapper.builder().build();
        var issued = new AtomicInteger();
        var deliveries = new AtomicInteger();
        var delivered = new AtomicReference<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        try {
            server.createContext("/oauth/access_token", exchange -> {
                exchange.getRequestBody().readAllBytes();
                respond(exchange, 200,
                    "{\"access_token\":\"test-" + issued.incrementAndGet() + "\",\"expires_in\":3600}");
            });
            server.createContext("/smtp/emails", exchange -> {
                delivered.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                deliveries.incrementAndGet();
                if ("Bearer test-1".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                    respond(exchange, 401, "{}");
                } else {
                    respond(exchange, 200, "{\"result\":true}");
                }
            });
            server.start();
            var sender = new SendPulseRestEmailSender(json, "test-id", "test-secret", "sender@example.invalid",
                Duration.ofSeconds(5), URI.create("http://127.0.0.1:" + server.getAddress().getPort()));
            var message = new EmailMessage("recipient@example.invalid", "Verification", "<private>");
            sender.send(message).block();
            sender.send(message).block();
            assertEquals(2, issued.get());
            assertEquals(3, deliveries.get());
            var email = json.readTree(delivered.get()).path("email");
            assertEquals("recipient@example.invalid", email.path("to").get(0).path("email").asText());
            assertEquals("<private>", email.path("text").asText());
            assertTrue(new String(Base64.getDecoder().decode(email.path("html").asText()), StandardCharsets.UTF_8)
                .contains("&lt;private&gt;"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void rejectsProviderFailureWithoutExposingResponse() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        try {
            server.createContext("/oauth/access_token",
                exchange -> respond(exchange, 200, "{\"access_token\":\"test-token\",\"expires_in\":3600}"));
            server.createContext("/smtp/emails",
                exchange -> respond(exchange, 200, "{\"result\":false,\"message\":\"raw-provider-details\"}"));
            server.start();
            var sender = new SendPulseRestEmailSender(JsonMapper.builder().build(), "test-id", "test-secret",
                "sender@example.invalid", Duration.ofSeconds(5),
                URI.create("http://127.0.0.1:" + server.getAddress().getPort()));
            var error = assertThrows(EmailDeliveryException.class,
                () -> sender.send(new EmailMessage("recipient@example.invalid", "Verification", "content"))
                    .block());
            assertFalse(error.getMessage().contains("raw-provider-details"));
        } finally {
            server.stop(0);
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        try (exchange) {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }
}
