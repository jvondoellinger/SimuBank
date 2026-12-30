package com.jvond.simubank.apis.authentication.application.features.listusersessions;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.apis.authentication.configs.AuthenticationAdministrators;
import com.jvond.simubank.shared.queries.*;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
@Component
public final class ListUserSessionsHandler
    implements
        QueryHandler<java.util.List<AuthenticationService.SessionView>> {
    private final AuthenticationService authentication;
    private final AuthenticationAdministrators administrators;

    public ListUserSessionsHandler(
        AuthenticationService authentication,
        AuthenticationAdministrators administrators) {
        this.authentication = authentication;
        this.administrators = administrators;
    }

    @Override
    public Mono<java.util.List<AuthenticationService.SessionView>> handle(
        Query<java.util.List<AuthenticationService.SessionView>> input) {
        ListUserSessionsQuery operation = (ListUserSessionsQuery) input;
        return Mono.fromCallable(() -> administrators.require(operation.token()))
            .flatMap(token -> authentication.listForUser(token, operation.userId()));
    }
}
