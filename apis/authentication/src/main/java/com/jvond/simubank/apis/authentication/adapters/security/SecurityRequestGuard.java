package com.jvond.simubank.apis.authentication.adapters.security;

import com.jvond.simubank.apis.authentication.adapters.redis.AuthenticationRateLimiter;
import com.jvond.simubank.apis.authentication.application.http.ClientAddress;
import com.jvond.simubank.apis.authentication.configs.AuthenticationCookieProperties;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.server.*;
import reactor.core.publisher.Mono;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

@Component
public final class SecurityRequestGuard {
    public static final Set<String> CODE_ROUTES = Set.of("/api/users/email-verifications",
        "/api/users/email-verifications/confirm", "/api/users/password-recovery",
        "/api/users/password-recovery/confirm", "/api/users/deletion/cancellation",
        "/api/users/deletion/cancellation/confirm", "/users/verify");
    public static final Set<String> QSTASH_ROUTES = Set.of("/internal/users/deletions/process",
        "/internal/accounts/scheduled-payments/process");

    private final AuthenticationCookieProperties properties;
    private final AuthenticationRateLimiter limiter;
    private final ClientAddress addresses;
    private final SecurityErrorWriter errors;
    private final StripeWebhookGuard stripe;
    private final Predicate<String> qstashAddresses;

    public SecurityRequestGuard(
        AuthenticationCookieProperties properties,
        AuthenticationRateLimiter limiter,
        ClientAddress addresses,
        SecurityErrorWriter errors,
        StripeWebhookGuard stripe,
        @Value("${authentication.qstash-webhook.allowed-cidrs:}") String qstashCidrs) {
        this.properties = properties;
        this.limiter = limiter;
        this.addresses = addresses;
        this.errors = errors;
        this.stripe = stripe;
        this.qstashAddresses = qstashCidrs.isBlank()
            ? ignored -> true
            : ClientAddress.matchesAnyNetwork(qstashCidrs);
    }

    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        var request = exchange.getRequest();
        HttpMethod method = request.getMethod();
        if (method == HttpMethod.GET || method == HttpMethod.HEAD || method == HttpMethod.OPTIONS)
            return chain.filter(exchange);
        String path = request.getPath()
            .pathWithinApplication()
            .elements()
            .stream()
            .map(element -> element instanceof PathContainer.PathSegment segment
                ? segment.valueToMatch()
                : element.value())
            .collect(Collectors.joining());
        if (method == HttpMethod.POST && QSTASH_ROUTES.contains(path)) {
            return qstashAddresses.test(addresses.resolve(request))
                ? chain.filter(exchange)
                : errors.write(exchange, ACCESS_DENIED);
        }

        if (method == HttpMethod.POST && path.equals("/internal/payments/stripe/webhook"))
            return stripe.filter(exchange, chain);
        boolean code = method == HttpMethod.POST && CODE_ROUTES.contains(path);
        if (!code) {
            String origin = request.getHeaders().getOrigin();
            if (origin == null || !properties.allowedOrigins().contains(origin))
                return errors.write(exchange, ACCESS_DENIED);
        }
        String bucket = rateBucket(method, path, code);
        if (bucket == null)
            return chain.filter(exchange);
        return limiter.check(bucket, addresses.resolve(request))
            .then(Mono.defer(() -> chain.filter(exchange)))
            .onErrorResume(AuthenticationException.class, error -> errors.write(exchange, error.reason()));
    }

    private String rateBucket(HttpMethod method, String path, boolean code) {
        if (code || path.equals("/api/users/register"))
            return path;
        if (path.startsWith("/api/authentication/")) {
            if (method == HttpMethod.DELETE)
                return "session-revocation";
            if (method == HttpMethod.POST)
                return path;
        }
        return null;
    }
}
