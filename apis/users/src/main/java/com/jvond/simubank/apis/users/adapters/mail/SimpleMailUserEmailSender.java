package com.jvond.simubank.apis.users.adapters.mail;

import com.jvond.simubank.apis.users.domain.exceptions.EmailDeliveryException;
import com.jvond.simubank.apis.users.domain.ports.UserEmailSender;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;

import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
public final class SimpleMailUserEmailSender implements UserEmailSender {
    private static final Logger LOG = LoggerFactory.getLogger(SimpleMailUserEmailSender.class);
    private final WebClient client;
    private final URI endpoint;
    private final String apiKey;
    private final String sender;
    private final String publicBaseUrl;
    private final boolean devMode;
    private final Duration timeout;

    public SimpleMailUserEmailSender(WebClient.Builder builder,
                                    @Value("${users.email.simplemail.endpoint}") URI endpoint,
                                    @Value("${users.email.simplemail.api-key}") String apiKey,
                                    @Value("${users.email.simplemail.sender}") String sender,
                                    @Value("${users.verification.public-base-url}") URI publicBaseUrl,
                                    @Value("${users.email.simplemail.dev-mode}") boolean devMode,
                                    @Value("${users.email.simplemail.timeout}") Duration timeout) {
        requireSecureUrl(endpoint, "SIMPLEMAIL_API_URL");
        requireSecureUrl(publicBaseUrl, "USERS_PUBLIC_BASE_URL");
        if (apiKey == null || apiKey.isBlank() || apiKey.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("SIMPLEMAIL_API_KEY must be configured and contain no control characters.");
        }
        if (sender == null || sender.isBlank()) { throw new IllegalArgumentException("SIMPLEMAIL_SENDER_EMAIL must be configured."); }
        if (timeout == null || timeout.isZero() || timeout.isNegative()) { throw new IllegalArgumentException("SIMPLEMAIL_TIMEOUT must be positive."); }
        this.client = builder.clone().build();
        this.endpoint = endpoint;
        this.apiKey = apiKey;
        this.sender = new Email(sender).value();
        this.publicBaseUrl = publicBaseUrl.toString();
        this.devMode = devMode;
        this.timeout = timeout;
    }

    @Override
    public Mono<Void> sendVerification(UUID userId, Email email, String code) {
        return Mono.defer(() -> {
            UUID operationId = UUID.randomUUID();
            LOG.info("User verification email provider=SimpleMail operationId={} outcome=started", operationId);
            String link = UriComponentsBuilder.fromUriString(publicBaseUrl).path("/users/verify")
                    .queryParam("userId", userId).queryParam("code", code).build().toUriString();
            Map<String, Object> payload = Map.of(
                    "recipient", email.value(), "sender", sender,
                    "subject", "Verify your SimuBank email", "dev_mode", devMode,
                    "variables", Map.of("layout", "center", "app_name", "SimuBank", "app_url", publicBaseUrl,
                            "title_text", "Verify your email",
                            "body_text", "Your SimuBank verification code is: " + code
                                    + "\nThis code expires in 15 minutes and can only be used once.",
                            "cta_text", "Verify email", "cta_url", link));
            return client.post().uri(endpoint).contentType(MediaType.APPLICATION_JSON)
                    .header("token", apiKey).bodyValue(payload)
                    .exchangeToMono(response -> response.releaseBody().then(response.statusCode().is2xxSuccessful()
                            ? Mono.<Void>empty() : Mono.error(new EmailDeliveryException(null))))
                    .timeout(timeout)
                    .doOnSuccess(ignored -> LOG.info("User verification email provider=SimpleMail operationId={} outcome=accepted", operationId))
                    .onErrorMap(error -> {
                        LOG.error("User verification email provider=SimpleMail operationId={} outcome=failed errorType={}",
                                operationId, error.getClass().getName());
                        return new EmailDeliveryException(null);
                    })
                    .doFinally(signal -> {
                        if (signal == SignalType.CANCEL) {
                            LOG.warn("User verification email provider=SimpleMail operationId={} outcome=cancelled detail=Provider_may_still_accept_request", operationId);
                        }
                    });
        });
    }

    private static void requireSecureUrl(URI uri, String variable) {
        boolean loopback = uri != null && Set.of("localhost", "127.0.0.1", "[::1]").contains(uri.getHost() == null ? "" : uri.getHost());
        if (uri == null || uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null
                || !("https".equalsIgnoreCase(uri.getScheme()) || (loopback && "http".equalsIgnoreCase(uri.getScheme())))) {
            throw new IllegalArgumentException(variable + " must be an HTTPS URL without credentials, query, or fragment; HTTP is allowed only on loopback.");
        }
    }
}
