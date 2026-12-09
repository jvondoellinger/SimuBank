package com.jvond.simubank.apis.users.features.createuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.apis.users.domain.exceptions.UserEmailAlreadyInUseException;
import java.util.UUID;

@Component
public final class CreateUserHandler implements CommandHandler<User> {
    private final UserRepository users;
    public CreateUserHandler(UserRepository users) { this.users = users; }
    @Override
    public Mono<User> handle(Command<User> input) {
        return Mono.defer(() -> {
            CreateUserCommand command = (CreateUserCommand) input;
            Email email = new Email(command.email());
            return users.existsByEmail(email).flatMap(taken -> taken
                    ? Mono.error(new UserEmailAlreadyInUseException())
                    : users.save(User.register(UUID.randomUUID(), email, command.displayName())));
        });
    }
}
