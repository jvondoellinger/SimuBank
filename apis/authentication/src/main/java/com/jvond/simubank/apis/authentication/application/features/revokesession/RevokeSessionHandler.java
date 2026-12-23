package com.jvond.simubank.apis.authentication.application.features.revokesession;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class RevokeSessionHandler implements CommandHandler<Boolean> {
    private final AuthenticationService authentication;
    public RevokeSessionHandler(AuthenticationService authentication) { this.authentication = authentication; }
    @Override public Mono<Boolean> handle(Command<Boolean> input) {
        RevokeSessionCommand command = (RevokeSessionCommand) input;
        return authentication.authenticate(command.accessToken()).flatMap(token -> authentication.revoke(token, command.sessionId()).thenReturn(token.sessionId().equals(command.sessionId())));
    }
}
