package com.jvond.simubank.apis.users.application.features.requestpasswordrecovery;

import com.jvond.simubank.apis.users.domain.aggregates.UserOperation;
import com.jvond.simubank.apis.users.domain.entities.PasswordRecovery;
import com.jvond.simubank.apis.users.domain.exceptions.VerificationException;
import com.jvond.simubank.apis.users.domain.ports.*;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.commands.*;
import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class RequestPasswordRecoveryHandler implements CommandHandler<Void> {
    private static final Logger LOG = LoggerFactory.getLogger(RequestPasswordRecoveryHandler.class);
    private final PasswordRecoveryRepository recovery;
    private final VerificationCodes codes;
    private final UserEmailSender mail;

    public RequestPasswordRecoveryHandler(
        PasswordRecoveryRepository recovery,
        VerificationCodes codes,
        UserEmailSender mail) {
        this.recovery = recovery;
        this.codes = codes;
        this.mail = mail;
    }

    @Override
    public Mono<Void> handle(Command<Void> input) {
        return Mono.defer(() -> {
            Email email = new Email(((RequestPasswordRecoveryCommand) input).email());
            return recovery.withLockedAccount(email, (user, existing) -> {
                if (!UserOperation.RECOVER_PASSWORD.isAllowedFor(user.getStatus())) {
                    return Mono.empty();
                }
                String code = codes.generate();
                String digest = codes.passwordRecoveryDigest(user.getId(), user.getEmail(), code);
                PasswordRecovery challenge;
                try {
                    challenge = existing.orElseGet(() -> PasswordRecovery.issue(user, digest));
                    if (existing.isPresent()) {
                        challenge.replace(user, digest);
                    }
                } catch (VerificationException limited) {
                    if (limited.getReason() != VerificationException.Reason.RATE_LIMITED) {
                        return Mono.error(limited);
                    }
                    LOG.warn("Password recovery request outcome=rate_limited");
                    return Mono.empty();
                }
                return recovery.save(challenge).thenReturn(new Delivery(user.getEmail(), code));
            })
                .flatMap(delivery -> mail.sendPasswordRecovery(delivery.email(), delivery.code())
                    .onErrorResume(EmailDeliveryException.class, error -> {
                        LOG.warn("Password recovery email outcome=delivery_failed");
                        return Mono.empty();
                    }))
                .then();
        });
    }

    private record Delivery(Email email, String code) {
        @Override
        public String toString() {
            return "Delivery[redacted]";
        }
    }
}
