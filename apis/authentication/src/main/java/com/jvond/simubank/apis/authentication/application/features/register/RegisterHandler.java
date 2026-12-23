package com.jvond.simubank.apis.authentication.application.features.register;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class RegisterHandler implements CommandHandler<AuthenticationService.Registration> {
    private final AuthenticationService authentication;
    public RegisterHandler(AuthenticationService authentication) { this.authentication = authentication; }
    @Override public Mono<AuthenticationService.Registration> handle(Command<AuthenticationService.Registration> input) {
        RegisterCommand command = (RegisterCommand) input;
        return authentication.register(command.email(), command.displayName(), command.password());
    }
}
