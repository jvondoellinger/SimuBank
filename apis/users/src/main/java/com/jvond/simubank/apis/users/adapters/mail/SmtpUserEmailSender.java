package com.jvond.simubank.apis.users.adapters.mail;

import com.jvond.simubank.apis.users.domain.exceptions.EmailDeliveryException;
import com.jvond.simubank.apis.users.domain.ports.UserEmailSender;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;
import reactor.core.scheduler.Scheduler;
import java.util.UUID;

@Component
public final class SmtpUserEmailSender implements UserEmailSender {
    private static final Logger LOG = LoggerFactory.getLogger(SmtpUserEmailSender.class);
    private final JavaMailSender sender;
    private final Scheduler scheduler;
    private final String from;
    private final String publicBaseUrl;
    public SmtpUserEmailSender(JavaMailSender sender, @Qualifier("usersMailScheduler") Scheduler scheduler,
                              @Value("${users.verification.from}") String from,
                              @Value("${users.verification.public-base-url}") String publicBaseUrl) {
        this.sender = sender; this.scheduler = scheduler; this.from = from; this.publicBaseUrl = publicBaseUrl;
    }
    public Mono<Void> sendVerification(UUID userId, Email email, String code) {
        return Mono.defer(() -> {
            UUID operationId = UUID.randomUUID();
            LOG.info("User verification email operationId={} outcome=started", operationId);
            return Mono.<Void>fromRunnable(() -> {
                String link = UriComponentsBuilder.fromUriString(publicBaseUrl).path("/users/verify")
                        .queryParam("userId", userId).queryParam("code", code).build().toUriString();
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(from); message.setTo(email.value());
                message.setSubject("Verify your SimuBank email");
                message.setText("Your SimuBank verification code is: " + code
                        + "\n\nConfirm your email using this link:\n" + link
                        + "\n\nThis code expires in 15 minutes and can only be used once.");
                sender.send(message);
            }).subscribeOn(scheduler)
                    .doOnSuccess(ignored -> LOG.info("User verification email operationId={} outcome=completed", operationId))
                    .onErrorMap(error -> {
                        LOG.error("User verification email operationId={} outcome=failed errorType={}", operationId, error.getClass().getName());
                        return new EmailDeliveryException(error);
                    }).doFinally(signal -> {
                        if (signal == SignalType.CANCEL) {
                            LOG.warn("User verification email operationId={} outcome=cancelled detail=In-flight_SMTP_may_still_complete", operationId);
                        }
                    });
        });
    }
}
