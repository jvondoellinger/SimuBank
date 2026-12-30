package com.jvond.simubank.apis.authentication.application.features.revokeusersession;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.apis.authentication.configs.AuthenticationAdministrators;
import com.jvond.simubank.shared.commands.*;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
@Component
public final class RevokeUserSessionHandler implements CommandHandler<Void> {
    private final AuthenticationService authentication;
    private final AuthenticationAdministrators administrators;

    public RevokeUserSessionHandler(
        AuthenticationService authentication,
        AuthenticationAdministrators administrators) {
        this.authentication = authentication;
        this.administrators = administrators;
    }

    @Override
    public Mono<Void> handle(Command<Void> input) {
        RevokeUserSessionCommand operation = (RevokeUserSessionCommand) input;
        return Mono.fromCallable(() -> administrators.require(operation.token()))
            .flatMap(token -> authentication.revokeForUser(operation.userId(), operation.sessionId()));
    }
}
