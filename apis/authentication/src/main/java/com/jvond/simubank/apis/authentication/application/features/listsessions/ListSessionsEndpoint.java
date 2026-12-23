package com.jvond.simubank.apis.authentication.application.features.listsessions;
import com.jvond.simubank.apis.authentication.application.dispatch.AuthenticationQueryDispatcher;
import com.jvond.simubank.apis.authentication.application.http.AuthenticationHttp;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.http.*;
import reactor.core.publisher.Mono;

@RestController
public final class ListSessionsEndpoint {
    private final AuthenticationQueryDispatcher commands;
    private final AuthenticationHttp http;
    public ListSessionsEndpoint(AuthenticationQueryDispatcher commands, AuthenticationHttp http) {
        this.commands = commands;
        this.http = http;
    }
    @GetMapping("/api/authentication/sessions")
    public Mono<ResponseEntity<java.util.List<AuthenticationService.SessionView>>> execute(ServerWebExchange exchange) {
        return commands.handle(new ListSessionsQuery(http.access(exchange))).map(list -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(list));
    }
}
