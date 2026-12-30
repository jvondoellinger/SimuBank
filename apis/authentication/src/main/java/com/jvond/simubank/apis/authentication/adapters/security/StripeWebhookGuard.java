package com.jvond.simubank.apis.authentication.adapters.security;

import com.jvond.simubank.apis.authentication.application.http.ClientAddress;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.buffer.*;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.*;
import reactor.core.publisher.*;
import java.time.Instant;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.ACCESS_DENIED;

@Component
final class StripeWebhookGuard {
    private final StripeWebhookVerifier verifier;
    private final ClientAddress addresses;
    private final SecurityErrorWriter errors;
    private final int maxBytes;

    StripeWebhookGuard(
        StripeWebhookVerifier verifier,
        ClientAddress addresses,
        SecurityErrorWriter errors,
        @Value("${authentication.stripe-webhook.max-body-bytes:1048576}") int maxBytes) {
        this.verifier = verifier;
        this.addresses = addresses;
        this.errors = errors;
        this.maxBytes = maxBytes;
        if (maxBytes < 1)
            throw new IllegalArgumentException("INVALID_STRIPE_WEBHOOK_BODY_LIMIT");
    }

    Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (!verifier.allows(addresses.resolve(exchange.getRequest())))
            return errors.write(exchange, ACCESS_DENIED);
        var signature = exchange.getRequest().getHeaders().get("Stripe-Signature");
        if (signature == null || signature.size() != 1)
            return errors.write(exchange, ACCESS_DENIED);
        return DataBufferUtils.join(exchange.getRequest().getBody(), maxBytes).map(buffer -> {
            byte[] payload = new byte[buffer.readableByteCount()];
            try {
                buffer.read(payload);
                return payload;
            } finally {
                DataBufferUtils.release(buffer);
            }
        }).defaultIfEmpty(new byte[0]).flatMap(payload -> {
            if (payload.length == 0 || !verifier.verify(signature.getFirst(), payload, Instant.now()))
                return errors.write(exchange, ACCESS_DENIED);
            var request = new ServerHttpRequestDecorator(exchange.getRequest()) {
                @Override
                public Flux<DataBuffer> getBody() {
                    return Flux.defer(() -> Flux.just(exchange.getResponse().bufferFactory().wrap(payload)));
                }
            };
            return chain.filter(exchange.mutate().request(request).build());
        }).onErrorResume(DataBufferLimitException.class, error -> errors.write(exchange, ACCESS_DENIED));
    }
}
