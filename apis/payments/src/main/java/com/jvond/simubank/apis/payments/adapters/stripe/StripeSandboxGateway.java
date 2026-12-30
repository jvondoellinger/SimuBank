package com.jvond.simubank.apis.payments.adapters.stripe;

import java.net.URI;
import java.time.Duration;
import java.util.function.Function;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriBuilder;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;

@Component
public final class StripeSandboxGateway {
    private final WebClient api;
    private final Duration timeout;
    private final boolean configured;

    StripeSandboxGateway(
            @Value("${banking.payments.stripe.api-key:}") String key,
            @Value("${banking.payments.stripe.api-version:2026-12-16.endive}") String version,
            @Value("${banking.payments.stripe.timeout:15s}") Duration timeout) {
        configured = !key.isBlank();
        if (configured && !key.startsWith("sk_test_") && !key.startsWith("rk_test_")) {
            throw new IllegalArgumentException("STRIPE_TEST_KEY_REQUIRED");
        }
        this.timeout = timeout;
        var builder = WebClient.builder()
                .baseUrl("https://api.stripe.com/v1")
                .defaultHeader("Stripe-Version", version);
        if (configured) {
            builder.defaultHeaders(headers -> headers.setBearerAuth(key));
        }
        this.api = builder.build();
    }

    public boolean configured() {
        return configured;
    }

    Mono<JsonNode> get(Function<UriBuilder, URI> uri) {
        if (!configured) {
            return Mono.error(new IllegalStateException("STRIPE_SANDBOX_NOT_CONFIGURED"));
        }
        return api.get()
                .uri(uri)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(timeout)
                .doOnNext(StripeSandboxGateway::requireSandbox);
    }

    Mono<JsonNode> post(String path, String idempotencyKey, MultiValueMap<String, String> form) {
        if (!configured) {
            return Mono.error(new IllegalStateException("STRIPE_SANDBOX_NOT_CONFIGURED"));
        }
        return api.post()
                .uri(path)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData(form))
                .exchangeToMono(response -> response.bodyToMono(JsonNode.class).flatMap(json -> {
                    if (response.statusCode().is2xxSuccessful()) {
                        return Mono.just(json);
                    }
                    int status = response.statusCode().value();
                    String type = text(json.path("error"), "type");
                    if (status == 402 || status == 400 && "invalid_request_error".equals(type)) {
                        return Mono.just(json);
                    }
                    return Mono.error(new IllegalStateException("STRIPE_PROVIDER_UNAVAILABLE"));
                }))
                .timeout(timeout)
                .switchIfEmpty(Mono.error(new IllegalStateException("STRIPE_PROVIDER_EMPTY_RESPONSE")));
    }

    static void requireSandbox(JsonNode value) {
        if (!value.has("livemode") || value.path("livemode").asBoolean(true)) {
            throw new IllegalStateException("STRIPE_LIVE_RESPONSE_REJECTED");
        }
    }

    static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isString() ? value.asText() : null;
    }
}
