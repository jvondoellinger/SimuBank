package com.jvond.simubank.apis.authentication.application.features.refresh;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class RefreshHandler implements CommandHandler<AuthenticationService.IssuedTokens> {
    private final AuthenticationService authentication;

    public RefreshHandler(AuthenticationService authentication) {
        this.authentication = authentication;
    }

    @Override
    public Mono<AuthenticationService.IssuedTokens> handle(Command<AuthenticationService.IssuedTokens> input) {
        RefreshCommand command = (RefreshCommand) input;
        return authentication.refresh(command.token());
    }
}
