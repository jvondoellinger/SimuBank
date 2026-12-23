package com.jvond.simubank.apis.authentication.application.features.listsessions;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class ListSessionsHandler implements QueryHandler<java.util.List<AuthenticationService.SessionView>> {
    private final AuthenticationService authentication;
    public ListSessionsHandler(AuthenticationService authentication) { this.authentication = authentication; }
    @Override public Mono<java.util.List<AuthenticationService.SessionView>> handle(Query<java.util.List<AuthenticationService.SessionView>> input) {
        ListSessionsQuery command = (ListSessionsQuery) input;
        return authentication.authenticate(command.accessToken()).flatMap(authentication::list);
    }
}
