package com.jvond.simubank.apis.users.application.features.updateuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.apis.users.domain.exceptions.UserEmailAlreadyInUseException;

@Component
public final class UpdateUserHandler implements CommandHandler<User> {
    private final UserRepository users;
    public UpdateUserHandler(UserRepository users) { this.users = users; }
    @Override
    public Mono<User> handle(Command<User> input) {
        return Mono.defer(() -> {
            UpdateUserCommand command = (UpdateUserCommand) input;
            Email email = new Email(command.email());
            return users.findById(command.userId()).flatMap(user ->
                    (user.getEmail().equals(email) ? Mono.just(false) : users.existsByEmail(email)).flatMap(taken -> {
                        if (taken) { return Mono.error(new UserEmailAlreadyInUseException()); }
                        user.updateProfile(email, command.displayName());
                        return users.save(user);
                    }));
        });
    }
}
