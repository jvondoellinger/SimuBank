package com.jvond.simubank.apis.users.application.features.scheduledeletion;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class ScheduleDeletionHandler implements CommandHandler<User> {
    private final UserRepository users;
    public ScheduleDeletionHandler(UserRepository users) { this.users = users; }

    @Override
    public Mono<User> handle(Command<User> input) {
        return Mono.defer(() -> {
            ScheduleDeletionCommand command = (ScheduleDeletionCommand) input;
            return users.findById(command.userId())
                    .flatMap(user -> {
                        user.scheduleDeletion();
                        return users.save(user);
                    });
        });
    }
}
