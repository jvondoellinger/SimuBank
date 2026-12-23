package com.jvond.simubank.apis.authentication.application.features.logout;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class LogoutHandler implements CommandHandler<Void> {
    private final AuthenticationService authentication;
    public LogoutHandler(AuthenticationService authentication) { this.authentication = authentication; }
    @Override public Mono<Void> handle(Command<Void> input) {
        LogoutCommand command = (LogoutCommand) input;
        return authentication.logout(command.accessToken(), command.refreshToken());
    }
}
