package com.jvond.simubank.apis.authentication.application.features.listsessions;
import com.jvond.simubank.apis.authentication.application.dispatch.AuthenticationQueryDispatcher;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.jvond.simubank.apis.authentication.domain.valueobjects.AuthenticationToken;
import org.springframework.http.*;
import reactor.core.publisher.Mono;

@RestController
public final class ListSessionsEndpoint {
    private final AuthenticationQueryDispatcher commands;

    public ListSessionsEndpoint(AuthenticationQueryDispatcher commands) {
        this.commands = commands;
    }

    @GetMapping("/api/authentication/sessions")
    public Mono<ResponseEntity<java.util.List<AuthenticationService.SessionView>>> execute(
        @AuthenticationPrincipal AuthenticationToken token) {
        return commands.handle(new ListSessionsQuery(token))
            .map(list -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(list));
    }
}
