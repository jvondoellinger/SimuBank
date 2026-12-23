package com.jvond.simubank.apis.authentication.application.features.refresh;
import com.jvond.simubank.apis.authentication.application.dispatch.AuthenticationCommandDispatcher;
import com.jvond.simubank.apis.authentication.application.http.AuthenticationHttp;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.http.*;
import reactor.core.publisher.Mono;

@RestController
public final class RefreshEndpoint {
    private final AuthenticationCommandDispatcher commands;
    private final AuthenticationHttp http;
    public RefreshEndpoint(AuthenticationCommandDispatcher commands, AuthenticationHttp http) {
        this.commands = commands;
        this.http = http;
    }
    @PostMapping("/api/authentication/refresh")
    public Mono<ResponseEntity<AuthenticationHttp.TokenTiming>> execute(ServerWebExchange exchange) {
        return http.check(exchange, "refresh").then(commands.handle(new RefreshCommand(http.refresh(exchange)))).map(tokens -> http.response(exchange, tokens));
    }
}
