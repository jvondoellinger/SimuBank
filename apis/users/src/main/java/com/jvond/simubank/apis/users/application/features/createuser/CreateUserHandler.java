package com.jvond.simubank.apis.users.application.features.createuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.apis.users.domain.exceptions.UserEmailAlreadyInUseException;
import java.util.UUID;
import java.util.Arrays;
import com.jvond.simubank.shared.passwords.PasswordHasher;
import com.jvond.simubank.apis.users.domain.valueobjects.PasswordHash;
import com.jvond.simubank.apis.users.domain.policies.UserPasswordPolicy;

@Component
public final class CreateUserHandler implements CommandHandler<User> {
    private final UserRepository users;
    private final PasswordHasher passwords;

    public CreateUserHandler(UserRepository users, PasswordHasher passwords) {
        this.users = users;
        this.passwords = passwords;
    }

    @Override
    public Mono<User> handle(Command<User> input) {
        return Mono.defer(() -> {
            CreateUserCommand command = (CreateUserCommand) input;
            UserPasswordPolicy.validate(command.password());
            Email email = new Email(command.email());
            User user = User.register(UUID.randomUUID(), email, command.displayName());
            return users.existsByEmail(email)
                .flatMap(taken -> taken
                    ? Mono.error(new UserEmailAlreadyInUseException())
                    : Mono
                        .using(() -> command.password().toCharArray(), passwords::hash,
                            raw -> Arrays.fill(raw, '\0'))
                        .map(encoded -> {
                            user.createPassword(new PasswordHash(encoded));
                            return user;
                        })
                        .flatMap(users::save));
        });
    }
}
