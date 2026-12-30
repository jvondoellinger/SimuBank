package com.jvond.simubank.apis.users.application.features.confirmdeletioncancellation;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.entities.PasswordRecovery;
import com.jvond.simubank.apis.users.domain.exceptions.VerificationException;
import com.jvond.simubank.apis.users.domain.ports.*;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.commands.*;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.time.Instant;
import static com.jvond.simubank.apis.users.domain.exceptions.VerificationException.Reason.*;

@Component
public final class ConfirmDeletionCancellationHandler implements CommandHandler<Void> {
    private final DeletionCancellationRepository cancellations;
    private final VerificationCodes codes;

    public ConfirmDeletionCancellationHandler(
        DeletionCancellationRepository cancellations,
        VerificationCodes codes) {
        this.cancellations = cancellations;
        this.codes = codes;
    }

    @Override
    public Mono<Void> handle(Command<Void> input) {
        ConfirmDeletionCancellationCommand request = (ConfirmDeletionCancellationCommand) input;
        if (request.code() == null || !request.code().matches("[0-9]{8}"))
            return Mono.error(new VerificationException(INVALID_CODE));
        return Mono.defer(() -> cancellations.withLockedAccount(new Email(request.email()), (user, existing) -> {
            if (user.getStatus() != UserStatus.DELETION_SCHEDULED || existing.isEmpty()
                || !Instant.now().isBefore(user.snapshot().deletionScheduledAt()))
                return Mono.just(new Result(INVALID_CODE));
            PasswordRecovery challenge = existing.orElseThrow();
            boolean accepted;
            try {
                accepted = challenge.verify(user,
                    codes.deletionCancellationDigest(user.getId(), user.getEmail(), request.code()));
            } catch (VerificationException invalid) {
                return Mono.just(new Result(invalid.getReason()));
            }
            if (!accepted)
                return cancellations.save(challenge).thenReturn(new Result(INVALID_CODE));
            user.cancelDeletion();
            return cancellations.complete(user, challenge).thenReturn(new Result(null));
        })).defaultIfEmpty(new Result(INVALID_CODE)).flatMap(result -> {
            if (result.reason() != null)
                return Mono.error(new VerificationException(result.reason()));
            return Mono.empty();
        });
    }

    private record Result(VerificationException.Reason reason) {
    }
}
