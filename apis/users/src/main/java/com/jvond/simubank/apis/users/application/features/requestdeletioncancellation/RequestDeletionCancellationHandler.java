package com.jvond.simubank.apis.users.application.features.requestdeletioncancellation;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.entities.PasswordRecovery;
import com.jvond.simubank.apis.users.domain.exceptions.VerificationException;
import com.jvond.simubank.apis.users.domain.ports.*;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.commands.*;
import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.time.Instant;
import static com.jvond.simubank.apis.users.domain.exceptions.VerificationException.Reason.*;

@Component
public final class RequestDeletionCancellationHandler implements CommandHandler<Void> {
    private final DeletionCancellationRepository cancellations;
    private final VerificationCodes codes;
    private final UserEmailSender mail;

    public RequestDeletionCancellationHandler(
        DeletionCancellationRepository cancellations,
        VerificationCodes codes,
        UserEmailSender mail) {
        this.cancellations = cancellations;
        this.codes = codes;
        this.mail = mail;
    }

    @Override
    public Mono<Void> handle(Command<Void> input) {
        RequestDeletionCancellationCommand request = (RequestDeletionCancellationCommand) input;
        return Mono.defer(() -> cancellations.withLockedAccount(new Email(request.email()), (user, existing) -> {
            if (user.getStatus() != UserStatus.DELETION_SCHEDULED
                || !Instant.now().isBefore(user.snapshot().deletionScheduledAt()))
                return Mono.empty();
            String code = codes.generate();
            String digest = codes.deletionCancellationDigest(user.getId(), user.getEmail(), code);
            PasswordRecovery challenge;
            try {
                challenge = existing.orElseGet(() -> PasswordRecovery.issue(user, digest));
                if (existing.isPresent())
                    challenge.replace(user, digest);
            } catch (VerificationException limited) {
                if (limited.getReason() == RATE_LIMITED)
                    return Mono.empty();
                return Mono.error(limited);
            }
            return cancellations.save(challenge).thenReturn(new Delivery(user.getEmail(), code));
        }))
            .flatMap(delivery -> mail.sendDeletionCancellation(delivery.email(), delivery.code())
                .onErrorResume(EmailDeliveryException.class, error -> Mono.empty()))
            .then();
    }

    private record Delivery(Email email, String code) {
        @Override
        public String toString() {
            return "Delivery[redacted]";
        }
    }
}
