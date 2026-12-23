package com.jvond.simubank.apis.authentication.application.features.login;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class LoginHandler implements CommandHandler<AuthenticationService.IssuedTokens> {
    private final AuthenticationService authentication;
    public LoginHandler(AuthenticationService authentication) { this.authentication = authentication; }
    @Override public Mono<AuthenticationService.IssuedTokens> handle(Command<AuthenticationService.IssuedTokens> input) {
        LoginCommand command = (LoginCommand) input;
        return authentication.login(command.email(), command.password());
    }
}
