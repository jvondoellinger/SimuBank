package com.jvond.simubank.shared.adapters.email.sendpulse;
import com.jvond.simubank.shared.observability.OperationTelemetry;

import com.jvond.simubank.shared.configs.SendPulseProperties;
import com.jvond.simubank.shared.email.EmailMessage;
import com.jvond.simubank.shared.email.EmailSender;
import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;
import reactor.core.scheduler.Scheduler;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * <p><strong>en-US:</strong> Sends provider-independent email through authenticated SendPulse SMTP.</p>
 * <p><strong>pt-BR:</strong> Envia e-mail independente de provedor pelo SMTP autenticado do SendPulse.</p>
 */
@Component
public final class SendPulseEmailSender implements EmailSender {
    private static final Logger LOG = LoggerFactory.getLogger(SendPulseEmailSender.class);
    private final SendPulseProperties settings;
    private final JavaMailSender sender;
    private final Scheduler scheduler;

    public SendPulseEmailSender(SendPulseProperties settings, @Qualifier("sendPulseMailSender") JavaMailSender sender,
                                @Qualifier("sendPulseMailScheduler") Scheduler scheduler) {
        this.settings = settings;
        this.sender = sender;
        this.scheduler = scheduler;
    }

    @Override
    public Mono<Void> send(EmailMessage message) {
        return OperationTelemetry.measure("sendpulse", "send", () -> Mono.defer(() -> {
            UUID operationId = UUID.randomUUID();
            var smtpErrorType = new AtomicReference<String>();
            LOG.info("Email delivery provider=SendPulse operationId={} outcome=started", operationId);
            return Mono.<Void>fromCallable(() -> {
                try {
                    var mime = sender.createMimeMessage();
                    var helper = new MimeMessageHelper(mime, true, StandardCharsets.UTF_8.name());
                    helper.setFrom(settings.sender());
                    helper.setTo(message.recipient());
                    helper.setSubject(message.subject());
                    helper.setText(text(message), html(message));
                    sender.send(mime);
                    return null;
                } catch (Exception error) {
                    // en-US: Sanitize before a canceled worker can discard an exception.
                    // pt-BR: Sanitiza antes que um worker cancelado possa descartar uma exception.
                    smtpErrorType.set(error.getClass().getName());
                    throw new EmailDeliveryException(null);
                }
            }).subscribeOn(scheduler).timeout(settings.deliveryTimeout())
                    .doOnSuccess(ignored -> LOG.info("Email delivery provider=SendPulse operationId={} outcome=accepted", operationId))
                    .onErrorMap(error -> {
                        LOG.error("Email delivery provider=SendPulse operationId={} outcome=failed errorType={}",
                                operationId, smtpErrorType.get() == null ? error.getClass().getName() : smtpErrorType.get());
                        return new EmailDeliveryException(null);
                    })
                    .doFinally(signal -> {
                        if (signal == SignalType.CANCEL) {
                            LOG.warn("Email delivery provider=SendPulse operationId={} outcome=cancelled detail=SMTP_may_still_accept_message", operationId);
                        }
                    });
        }));
    }

    private static String text(EmailMessage message) {
        String text = message.body();
        if (message.actionUrl() != null) { text += "\n\n" + message.actionText() + ": " + message.actionUrl(); }
        if (message.applicationUrl() != null) { text += "\n\n" + message.applicationUrl(); }
        return text;
    }

    private static String html(EmailMessage message) {
        String html = "<!doctype html><html lang=\"en-US\"><body><h1>" + escape(message.subject())
                + "</h1><p>" + escape(message.body()).replace("\n", "<br>") + "</p>";
        if (message.actionUrl() != null) {
            html += "<p><a href=\"" + escape(message.actionUrl().toString()) + "\">" + escape(message.actionText()) + "</a></p>";
        }
        if (message.applicationUrl() != null) {
            html += "<p><a href=\"" + escape(message.applicationUrl().toString()) + "\">Application</a></p>";
        }
        return html + "</body></html>";
    }

    private static String escape(String value) { return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&#39;"); }
}
