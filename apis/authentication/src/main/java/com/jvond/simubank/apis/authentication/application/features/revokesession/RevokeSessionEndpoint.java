package com.jvond.simubank.apis.authentication.application.features.revokesession;
import com.jvond.simubank.apis.authentication.application.dispatch.AuthenticationCommandDispatcher;
import com.jvond.simubank.apis.authentication.application.http.AuthenticationHttp;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.jvond.simubank.apis.authentication.domain.valueobjects.AuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.http.*;
import reactor.core.publisher.Mono;

@RestController
public final class RevokeSessionEndpoint {
    private final AuthenticationCommandDispatcher commands;
    private final AuthenticationHttp http;

    public RevokeSessionEndpoint(AuthenticationCommandDispatcher commands, AuthenticationHttp http) {
        this.commands = commands;
        this.http = http;
    }

    @DeleteMapping("/api/authentication/sessions/{id}")
    public Mono<ResponseEntity<Void>> execute(
        @PathVariable java.util.UUID id,
        @AuthenticationPrincipal AuthenticationToken token,
        ServerWebExchange exchange) {
        return commands.handle(new RevokeSessionCommand(token, id)).map(current -> {
            if (current)
                http.clear(exchange);
            return ResponseEntity.noContent().<Void>build();
        });
    }
}
