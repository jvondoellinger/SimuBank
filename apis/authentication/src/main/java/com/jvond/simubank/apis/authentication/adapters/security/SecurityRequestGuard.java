package com.jvond.simubank.apis.authentication.adapters.security;

import com.jvond.simubank.apis.authentication.adapters.redis.AuthenticationRateLimiter;
import com.jvond.simubank.apis.authentication.application.http.ClientAddress;
import com.jvond.simubank.apis.authentication.configs.AuthenticationCookieProperties;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.http.HttpHeaders;
import org.springframework.security.web.server.csrf.CsrfWebFilter;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher.MatchResult;
import org.springframework.stereotype.Component;
import org.springframework.web.server.*;
import reactor.core.publisher.Mono;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

@Component
public final class SecurityRequestGuard {
	public static final Set<String> CODE_ROUTES = Set.of(
		"/api/users/email-verifications",
		"/api/users/email-verifications/confirm",
		"/api/users/password-recovery",
		"/api/users/password-recovery/confirm",
		"/api/users/deletion/cancellation",
		"/api/users/deletion/cancellation/confirm",
		"/users/verify"
	);
	public static final Set<String> QSTASH_ROUTES = Set.of(
		"/internal/users/deletions/process",
		"/internal/accounts/scheduled-payments/process"
	);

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
		@Value("${authentication.qstash-webhook.allowed-cidrs:}") String qstashCidrs
	) {
		this.properties = properties;
		this.limiter = limiter;
		this.addresses = addresses;
		this.errors = errors;
		this.stripe = stripe;
		this.qstashAddresses = qstashCidrs.isBlank() ? ignored -> true : ClientAddress.matchesAnyNetwork(qstashCidrs);
	}

	private String requestPath(ServerWebExchange exchange) {
		return exchange.getRequest()
			.getPath()
			.pathWithinApplication()
			.elements()
			.stream()
			.map(
				element -> element instanceof PathContainer.PathSegment segment
					? segment.valueToMatch()
					: element.value()
			)
			.collect(Collectors.joining());
	}

	private boolean trustedOrigin(ServerWebExchange exchange) {
		var origins = exchange.getRequest().getHeaders().get(HttpHeaders.ORIGIN);
		return origins != null && origins.size() == 1 && properties.allowedOrigins().contains(origins.getFirst());
	}

	public Mono<MatchResult> requiresCsrfToken(ServerWebExchange exchange) {
		String path = requestPath(exchange);
		boolean post = exchange.getRequest().getMethod() == HttpMethod.POST;

		// Signed callbacks do not use browser credentials.
		if (post && (QSTASH_ROUTES.contains(path) || path.equals("/internal/payments/stripe/webhook"))) {
			return MatchResult.notMatch();
		}

		// JSON clients prove origin or present a one-time code. HTML forms still need a token.
		if (path.startsWith("/api/") && (trustedOrigin(exchange) || (post && CODE_ROUTES.contains(path)))) {
			return MatchResult.notMatch();
		}

		return CsrfWebFilter.DEFAULT_CSRF_MATCHER.matches(exchange);
	}

	public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
		var request = exchange.getRequest();
		HttpMethod method = request.getMethod();

		if (method == HttpMethod.GET || method == HttpMethod.HEAD || method == HttpMethod.OPTIONS) {
			return chain.filter(exchange);
		}

		String path = requestPath(exchange);

		if (method == HttpMethod.POST && QSTASH_ROUTES.contains(path)) {
			return qstashAddresses.test(addresses.resolve(request))
				? chain.filter(exchange)
				: errors.write(exchange, ACCESS_DENIED);
		}

		if (method == HttpMethod.POST && path.equals("/internal/payments/stripe/webhook")) {
			return stripe.filter(exchange, chain);
		}

		boolean code = method == HttpMethod.POST && CODE_ROUTES.contains(path);

		if (!code && !trustedOrigin(exchange)) {
			return errors.write(exchange, ACCESS_DENIED);
		}

		String bucket = rateBucket(method, path, code);

		if (bucket == null) {
			return chain.filter(exchange);
		}

		return limiter.check(bucket, addresses.resolve(request))
			.then(Mono.defer(() -> chain.filter(exchange)))
			.onErrorResume(AuthenticationException.class, error -> errors.write(exchange, error.reason()));
	}

	private String rateBucket(HttpMethod method, String path, boolean code) {
		if (code || path.equals("/api/users/register")) {
			return path;
		}

		if (path.startsWith("/api/authentication/")) {
			if (method == HttpMethod.DELETE) {
				return "session-revocation";
			}

			if (method == HttpMethod.POST) {
				return path;
			}
		}

		return null;
	}
}
