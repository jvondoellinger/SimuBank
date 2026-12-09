package com.jvond.simubank.apis.users.features.changeuserstatus;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class ChangeUserStatusHandler implements CommandHandler<User> {
    private final UserRepository users;
    public ChangeUserStatusHandler(UserRepository users) { this.users = users; }
    @Override
    public Mono<User> handle(Command<User> input) {
        return Mono.defer(() -> {
            ChangeUserStatusCommand command = (ChangeUserStatusCommand) input;
            return users.findById(command.userId()).flatMap(user -> {
                switch (command.action()) {
                    case BLOCK -> user.block();
                    case UNBLOCK -> user.unblock();
                    case DEACTIVATE -> user.deactivate();
                }
                return users.save(user);
            });
        });
    }
}
