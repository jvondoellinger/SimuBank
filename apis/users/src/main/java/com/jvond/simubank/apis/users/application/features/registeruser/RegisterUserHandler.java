package com.jvond.simubank.apis.users.application.features.registeruser;

import com.jvond.simubank.apis.users.application.features.createuser.*;
import com.jvond.simubank.apis.users.application.features.requestverification.*;
import com.jvond.simubank.shared.commands.*;
import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class RegisterUserHandler implements CommandHandler<RegisterUserResponse> {
    private final CreateUserHandler create;
    private final RequestVerificationHandler verification;
    public RegisterUserHandler(CreateUserHandler create, RequestVerificationHandler verification) {
        this.create = create;
        this.verification = verification;
    }
    @Override public Mono<RegisterUserResponse> handle(Command<RegisterUserResponse> input) {
        RegisterUserCommand command = (RegisterUserCommand) input;
        return create.handle(new CreateUserCommand(command.email(), command.displayName(), command.password()))
                .flatMap(user -> verification.handle(new RequestVerificationCommand(user.getId()))
                        .map(expiry -> new RegisterUserResponse(user.getId(), user.getStatus().name(), true))
                        .onErrorResume(EmailDeliveryException.class, error ->
                                Mono.just(new RegisterUserResponse(user.getId(), user.getStatus().name(), false))));
    }
}
