package com.jvond.simubank.apis.users.application.features.confirmpasswordrecovery;

import com.jvond.simubank.apis.users.domain.aggregates.UserOperation;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.apis.users.domain.exceptions.VerificationException;
import com.jvond.simubank.apis.users.domain.policies.UserPasswordPolicy;
import com.jvond.simubank.apis.users.domain.ports.*;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.apis.users.domain.valueobjects.PasswordHash;
import com.jvond.simubank.shared.commands.*;
import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import com.jvond.simubank.shared.passwords.PasswordHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.Arrays;

import static com.jvond.simubank.apis.users.domain.exceptions.VerificationException.Reason.INVALID_CODE;

@Component
public final class ConfirmPasswordRecoveryHandler implements CommandHandler<Void> {
    private static final Logger LOG = LoggerFactory.getLogger(ConfirmPasswordRecoveryHandler.class);
    private final PasswordRecoveryRepository recovery;
    private final VerificationCodes codes;
    private final PasswordHasher passwords;
    private final UserEmailSender mail;

    public ConfirmPasswordRecoveryHandler(PasswordRecoveryRepository recovery, VerificationCodes codes,
                                          PasswordHasher passwords, UserEmailSender mail) {
        this.recovery = recovery;
        this.codes = codes;
        this.passwords = passwords;
        this.mail = mail;
    }

    @Override
    public Mono<Void> handle(Command<Void> input) {
        return Mono.defer(() -> {
            var command = (ConfirmPasswordRecoveryCommand) input;
            UserPasswordPolicy.validate(command.newPassword());
            if (command.code() == null || !command.code().matches("[0-9]{8}")) {
                return Mono.error(new InvalidUserDataException("Recovery code must contain exactly 8 digits."));
            }
            Email email = new Email(command.email());
            return recovery.withLockedAccount(email, (user, existing) -> {
                if (!UserOperation.RECOVER_PASSWORD.isAllowedFor(user.getStatus()) || existing.isEmpty()) {
                    return Mono.just(new Result(INVALID_CODE));
                }
                var challenge = existing.orElseThrow();
                String digest = codes.passwordRecoveryDigest(user.getId(), user.getEmail(), command.code());
                boolean accepted;
                try {
                    accepted = challenge.verify(user, digest);
                } catch (VerificationException rejected) {
                    return Mono.just(new Result(rejected.getReason()));
                }
                if (!accepted) {
                    return recovery.save(challenge).thenReturn(new Result(INVALID_CODE));
                }
                return Mono.using(() -> command.newPassword().toCharArray(), passwords::hash, raw -> Arrays.fill(raw, '\0'))
                        .flatMap(encoded -> {
                            user.recoverPassword(new PasswordHash(encoded));
                            return recovery.complete(user, challenge);
                        }).thenReturn(new Result(null));
            }).defaultIfEmpty(new Result(INVALID_CODE))
                    .flatMap(result -> {
                        if (result.failure() != null) {
                            return Mono.error(new VerificationException(result.failure()));
                        }
                        return mail.sendPasswordRecovered(email).onErrorResume(EmailDeliveryException.class, error -> {
                            LOG.warn("Password recovery notification outcome=delivery_failed");
                            return Mono.empty();
                        });
                    });
        });
    }

    private record Result(VerificationException.Reason failure) { }
}
