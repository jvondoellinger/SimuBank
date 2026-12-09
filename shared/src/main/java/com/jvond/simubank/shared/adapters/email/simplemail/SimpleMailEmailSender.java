package com.jvond.simubank.shared.adapters.email.simplemail;

import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import com.jvond.simubank.shared.email.EmailSender;
import com.jvond.simubank.shared.email.EmailMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;

import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;

@Component
public final class SimpleMailEmailSender implements EmailSender {
    private static final Logger LOG = LoggerFactory.getLogger(SimpleMailEmailSender.class);
    private final WebClient client;
    private final URI endpoint;
    private final String apiKey;
    private final String sender;
    private final boolean devMode;
    private final Duration timeout;

    public SimpleMailEmailSender(WebClient.Builder builder,
                                    @Value("${shared.email.simplemail.endpoint}") URI endpoint,
                                    @Value("${shared.email.simplemail.api-key}") String apiKey,
                                    @Value("${shared.email.simplemail.sender}") String sender,
                                    @Value("${shared.email.simplemail.dev-mode}") boolean devMode,
                                    @Value("${shared.email.simplemail.timeout}") Duration timeout) {
        requireSecureUrl(endpoint, "SIMPLEMAIL_API_URL");
        if (apiKey == null || apiKey.isBlank() || apiKey.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("SIMPLEMAIL_API_KEY must be configured and contain no control characters.");
        }
        if (sender == null || sender.isBlank()) { throw new IllegalArgumentException("SIMPLEMAIL_SENDER_EMAIL must be configured."); }
        if (timeout == null || timeout.isZero() || timeout.isNegative()) { throw new IllegalArgumentException("SIMPLEMAIL_TIMEOUT must be positive."); }
        this.client = builder.clone().build();
        this.endpoint = endpoint;
        this.apiKey = apiKey;
        if (sender.length() > 254 || !sender.matches("[^\\s@]+@[^\\s@]+") || sender.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("SIMPLEMAIL_SENDER_EMAIL must be a valid address.");
        }
        this.sender = sender;
        this.devMode = devMode;
        this.timeout = timeout;
    }

    @Override
    public Mono<Void> send(EmailMessage message) {
        return Mono.defer(() -> {
            UUID operationId = UUID.randomUUID();
            LOG.info("Email delivery provider=SimpleMail operationId={} outcome=started", operationId);
            Map<String, String> variables = new HashMap<>();
            variables.put("layout", "center");
            variables.put("app_name", "SimuBank");
            variables.put("title_text", message.subject());
            variables.put("body_text", message.body());
            if (message.applicationUrl() != null) { variables.put("app_url", message.applicationUrl().toString()); }
            if (message.actionUrl() != null) {
                variables.put("cta_text", message.actionText());
                variables.put("cta_url", message.actionUrl().toString());
            }
            Map<String, Object> payload = Map.of("recipient", message.recipient(), "sender", sender,
                    "subject", message.subject(), "dev_mode", devMode, "variables", variables);
            return client.post().uri(endpoint).contentType(MediaType.APPLICATION_JSON)
                    .header("token", apiKey).bodyValue(payload)
                    .exchangeToMono(response -> response.releaseBody().then(response.statusCode().is2xxSuccessful()
                            ? Mono.<Void>empty() : Mono.error(new EmailDeliveryException(null))))
                    .timeout(timeout)
                    .doOnSuccess(ignored -> LOG.info("Email delivery provider=SimpleMail operationId={} outcome=accepted", operationId))
                    .onErrorMap(error -> {
                        LOG.error("Email delivery provider=SimpleMail operationId={} outcome=failed errorType={}",
                                operationId, error.getClass().getName());
                        return new EmailDeliveryException(null);
                    })
                    .doFinally(signal -> {
                        if (signal == SignalType.CANCEL) {
                            LOG.warn("Email delivery provider=SimpleMail operationId={} outcome=cancelled detail=Provider_may_still_accept_request", operationId);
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
