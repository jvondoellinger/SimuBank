package com.jvond.simubank.apis.users.application.features.requestverification;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.entities.EmailVerification;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserStateException;
import com.jvond.simubank.apis.users.domain.ports.*;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.commands.*;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.time.Instant;

@Component
public final class RequestVerificationHandler implements CommandHandler<Instant> {
    private final UserRepository users;
    private final EmailVerificationRepository verifications;
    private final VerificationCodes codes;
    private final UserEmailSender mail;

    public RequestVerificationHandler(
        UserRepository users,
        EmailVerificationRepository verifications,
        VerificationCodes codes,
        UserEmailSender mail) {
        this.users = users;
        this.verifications = verifications;
        this.codes = codes;
        this.mail = mail;
    }

    public Mono<Instant> handle(Command<Instant> input) {
        return Mono.defer(() -> {
            RequestVerificationCommand command = (RequestVerificationCommand) input;
            Mono<User> target = command.email() == null
                ? users.findById(command.userId())
                : users.findByEmail(new Email(command.email()));
            return target.flatMap(this::issue);
        });
    }

    private Mono<Instant> issue(User user) {
        if (user.getStatus() != UserStatus.PENDING && user.getStatus() != UserStatus.INACTIVE) {
            return Mono
                .error(new InvalidUserStateException("Email verification requires a pending or inactive user."));
        }
        String code = codes.generate();
        String digest = codes.digest(user.getId(), user.getEmail(), code);
        return verifications.findByUserId(user.getId()).map(existing -> {
            existing.replace(user.getEmail(), digest);
            return existing;
        })
            .switchIfEmpty(Mono.fromSupplier(() -> EmailVerification.issue(user.getId(), user.getEmail(), digest)))
            .flatMap(verification -> verifications.save(user, verification))
            .flatMap(saved -> mail.sendVerification(user.getId(), user.getEmail(), code)
                .thenReturn(saved.snapshot().expiresAt()));
    }
}
