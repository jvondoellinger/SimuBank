package com.jvond.simubank.apis.users.application.features.verifyemail;
import com.jvond.simubank.apis.users.domain.aggregates.*;
import com.jvond.simubank.apis.users.domain.exceptions.*;
import com.jvond.simubank.apis.users.domain.ports.*;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.commands.*;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class VerifyEmailHandler implements CommandHandler<User> {
    private final UserRepository users;
    private final EmailVerificationRepository verifications;
    private final VerificationCodes codes;

    public VerifyEmailHandler(
        UserRepository users,
        EmailVerificationRepository verifications,
        VerificationCodes codes) {
        this.users = users;
        this.verifications = verifications;
        this.codes = codes;
    }

    public Mono<User> handle(Command<User> input) {
        return Mono.defer(() -> {
            VerifyEmailCommand command = (VerifyEmailCommand) input;
            if (command.code() == null || !command.code().matches("[0-9]{8}")) {
                return Mono
                    .error(new InvalidUserDataException("Verification code must contain exactly 8 digits."));
            }
            Mono<User> target = command.email() == null
                ? users.findById(command.userId())
                : users.findByEmail(new Email(command.email()));
            Mono<User> confirmation = target.flatMap(user -> {
                if (user.getStatus() != UserStatus.PENDING && user.getStatus() != UserStatus.INACTIVE) {
                    if (command.email() != null) {
                        return Mono.error(new VerificationException(VerificationException.Reason.INVALID_CODE));
                    }
                    return Mono.error(new InvalidUserStateException(
                        "This user cannot be activated through email verification."));
                }
                return verifications.findByUserId(user.getId())
                    .switchIfEmpty(
                        Mono.error(new VerificationException(VerificationException.Reason.INVALID_CODE)))
                    .flatMap(verification -> {
                        boolean accepted = verification.verify(user.getEmail(),
                            codes.digest(user.getId(), user.getEmail(), command.code()));
                        if (!accepted) {
                            return verifications.save(user, verification)
                                .then(Mono
                                    .error(new VerificationException(VerificationException.Reason.INVALID_CODE)));
                        }
                        user.activate();
                        return verifications.complete(user, verification);
                    });
            });
            return command.email() == null
                ? confirmation
                : confirmation.switchIfEmpty(
                    Mono.error(new VerificationException(VerificationException.Reason.INVALID_CODE)));
        });
    }
}
