package com.jvond.simubank.shared.adapters.email.sendpulse;

import com.jvond.simubank.shared.email.EmailMessage;
import com.jvond.simubank.shared.email.EmailSender;
import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import com.jvond.simubank.shared.observability.OperationTelemetry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@ConditionalOnProperty(name = "shared.email.sendpulse.transport", havingValue = "rest")
final class SendPulseRestEmailSender implements EmailSender {
    private static final URI BASE_URL = URI.create("https://api.sendpulse.com");
    private final HttpClient http;
    private final ObjectMapper json;
    private final URI baseUrl;
    private final String sender;
    private final Duration timeout;
    private final Mono<Token> authorization;

    @Autowired
    SendPulseRestEmailSender(
        ObjectMapper json,
        @Value("${shared.email.sendpulse.rest.client-id}") String clientId,
        @Value("${shared.email.sendpulse.rest.client-secret}") String clientSecret,
        @Value("${shared.email.sendpulse.sender}") String sender,
        @Value("${shared.email.sendpulse.delivery-timeout:15s}") Duration timeout) {
        this(json, clientId, clientSecret, sender, timeout, BASE_URL);
    }

    SendPulseRestEmailSender(
        ObjectMapper json,
        String clientId,
        String clientSecret,
        String sender,
        Duration timeout,
        URI baseUrl) {
        if (clientId.isBlank() || clientSecret.isBlank() || !sender.matches("[^\\s@]+@[^\\s@]+")) {
            throw new IllegalArgumentException("SendPulse REST credentials and verified sender are required.");
        }
        this.http = HttpClient.newBuilder().connectTimeout(timeout).build();
        this.json = json;
        this.sender = sender;
        this.timeout = timeout;
        this.baseUrl = baseUrl;
        this.authorization = Mono
            .defer(
                () -> post("/oauth/access_token",
                    Map.of("grant_type", "client_credentials", "client_id", clientId, "client_secret",
                        clientSecret),
                    null))
            .map(this::readToken)
            .cacheInvalidateIf(Token::expired);
    }

    @Override
    public Mono<Void> send(EmailMessage message) {
        return OperationTelemetry.measure("sendpulse", "send", () -> {
            var payload = Map.of("email",
                Map.of("subject", message.subject(), "text", EmailContent.text(message), "html",
                    Base64.getEncoder()
                        .encodeToString(EmailContent.html(message).getBytes(StandardCharsets.UTF_8)),
                    "from", Map.of("name", "SimuBank", "email", sender), "to",
                    List.of(Map.of("email", message.recipient()))));
            return authorization.flatMap(token -> deliver(payload, token, true))
                .timeout(timeout)
                .onErrorMap(error -> new EmailDeliveryException(null));
        });
    }

    private Mono<Void> deliver(Map<String, ?> payload, Token token, boolean retryUnauthorized) {
        return post("/smtp/emails", payload, token.value).flatMap(response -> {
            if (response.statusCode() == 401 && retryUnauthorized) {
                token.invalidated.set(true);
                return authorization.flatMap(refreshed -> deliver(payload, refreshed, false));
            }
            return body(response).path("result").asBoolean(false)
                ? Mono.empty()
                : Mono.error(new EmailDeliveryException(null));
        });
    }

    private Mono<HttpResponse<String>> post(String path, Map<String, ?> payload, String bearer) {
        var request = HttpRequest.newBuilder(baseUrl.resolve(path))
            .timeout(timeout)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)));
        if (bearer != null)
            request.header("Authorization", "Bearer " + bearer);
        return Mono.fromFuture(() -> http.sendAsync(request.build(), HttpResponse.BodyHandlers.ofString()));
    }

    private JsonNode body(HttpResponse<String> response) {
        if (response.statusCode() < 200 || response.statusCode() >= 300)
            throw new EmailDeliveryException(null);
        return json.readTree(response.body());
    }

    private Token readToken(HttpResponse<String> response) {
        JsonNode body = body(response);
        String value = body.path("access_token").asText("");
        long seconds = body.path("expires_in").asLong(0);
        if (value.isBlank() || seconds <= 0)
            throw new EmailDeliveryException(null);
        return new Token(value, Instant.now().plusSeconds(Math.max(1, Math.min(3600, seconds) - 15)));
    }

    private static final class Token {
        private final String value;
        private final Instant expiry;
        private final AtomicBoolean invalidated = new AtomicBoolean();

        private Token(String value, Instant expiry) {
            this.value = value;
            this.expiry = expiry;
        }

        private boolean expired() {
            return invalidated.get() || !Instant.now().isBefore(expiry);
        }
    }
}
