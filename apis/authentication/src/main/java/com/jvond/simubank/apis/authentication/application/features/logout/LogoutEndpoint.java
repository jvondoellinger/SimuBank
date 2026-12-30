package com.jvond.simubank.apis.authentication.application.features.logout;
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
public final class LogoutEndpoint {
    private final AuthenticationCommandDispatcher commands;
    private final AuthenticationHttp http;

    public LogoutEndpoint(AuthenticationCommandDispatcher commands, AuthenticationHttp http) {
        this.commands = commands;
        this.http = http;
    }

    @PostMapping("/api/authentication/logout")
    public Mono<ResponseEntity<Void>> execute(
        @AuthenticationPrincipal AuthenticationToken token,
        ServerWebExchange exchange) {
        return commands.handle(new LogoutCommand(token)).then(Mono.fromSupplier(() -> {
            http.clear(exchange);
            return ResponseEntity.noContent().<Void>build();
        }));
    }
}
