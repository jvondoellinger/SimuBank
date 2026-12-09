package com.jvond.simubank.shared.adapters.email.simplemail;

import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import com.jvond.simubank.shared.email.EmailSender;
import com.jvond.simubank.shared.email.EmailMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.jvond.simubank.shared.configs.SimpleMailProperties;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;

import java.util.Map;
import java.util.HashMap;
import java.util.UUID;

@Component
public final class SimpleMailEmailSender implements EmailSender {
    private static final Logger LOG = LoggerFactory.getLogger(SimpleMailEmailSender.class);
    private final WebClient client;
    private final SimpleMailProperties properties;

    public SimpleMailEmailSender(WebClient.Builder builder, SimpleMailProperties properties) {
        this.client = builder.clone().build();
        this.properties = properties;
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
            Map<String, Object> payload = Map.of("recipient", message.recipient(), "sender", properties.sender(),
                    "subject", message.subject(), "dev_mode", properties.devMode(), "variables", variables);
            return client.post().uri(properties.endpoint()).contentType(MediaType.APPLICATION_JSON)
                    .header("token", properties.apiKey()).bodyValue(payload)
                    .exchangeToMono(response -> response.releaseBody().then(response.statusCode().is2xxSuccessful()
                            ? Mono.<Void>empty() : Mono.error(new EmailDeliveryException(null))))
                    .timeout(properties.timeout())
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

}
