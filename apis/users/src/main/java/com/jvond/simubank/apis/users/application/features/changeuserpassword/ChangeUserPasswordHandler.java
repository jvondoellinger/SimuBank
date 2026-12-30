package com.jvond.simubank.apis.users.application.features.changeuserpassword;

import com.jvond.simubank.apis.users.domain.aggregates.*;
import com.jvond.simubank.apis.users.domain.exceptions.*;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.apis.users.domain.policies.UserPasswordPolicy;
import com.jvond.simubank.apis.users.domain.valueobjects.PasswordHash;
import com.jvond.simubank.shared.commands.*;
import com.jvond.simubank.shared.passwords.PasswordHasher;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.Arrays;

@Component
public final class ChangeUserPasswordHandler implements CommandHandler<User> {
    private final UserRepository users;
    private final PasswordHasher passwords;

    public ChangeUserPasswordHandler(UserRepository users, PasswordHasher passwords) {
        this.users = users;
        this.passwords = passwords;
    }

    @Override
    public Mono<User> handle(Command<User> input) {
        return Mono.defer(() -> {
            var command = (ChangeUserPasswordCommand) input;
            UserPasswordPolicy.validate(command.newPassword());
            if (command.currentPassword() == null
                || command.currentPassword().length() > UserPasswordPolicy.MAX_LENGTH) {
                return Mono.error(new InvalidUserDataException("The current password must be supplied."));
            }
            return users.findById(command.userId()).flatMap(user -> {
                if (!UserOperation.CHANGE_PASSWORD.isAllowedFor(user.getStatus())
                    || user.getPasswordHash().isEmpty()) {
                    return Mono.error(new InvalidUserStateException(
                        "This user cannot change a password through this operation."));
                }
                String existing = user.getPasswordHash().orElseThrow().value();
                return Mono
                    .using(() -> command.currentPassword().toCharArray(), raw -> passwords.matches(raw, existing),
                        raw -> Arrays.fill(raw, '\0'))
                    .flatMap(verified -> {
                        if (!verified) {
                            return Mono.error(new InvalidCurrentPasswordException());
                        }
                        if (command.currentPassword().equals(command.newPassword())) {
                            return Mono.error(new InvalidUserDataException(
                                "The new password must differ from the current password."));
                        }
                        return Mono
                            .using(() -> command.newPassword().toCharArray(), passwords::hash,
                                raw -> Arrays.fill(raw, '\0'))
                            .map(encoded -> {
                                user.changePassword(new PasswordHash(encoded));
                                return user;
                            })
                            .flatMap(users::save);
                    });
            });
        });
    }
}
