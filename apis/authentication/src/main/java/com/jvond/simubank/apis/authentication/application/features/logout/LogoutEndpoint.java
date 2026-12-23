package com.jvond.simubank.apis.authentication.application.features.logout;
import com.jvond.simubank.apis.authentication.application.dispatch.AuthenticationCommandDispatcher;
import com.jvond.simubank.apis.authentication.application.http.AuthenticationHttp;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import org.springframework.web.bind.annotation.*;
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
    public Mono<ResponseEntity<Void>> execute(ServerWebExchange exchange) {
        return http.check(exchange, "logout").then(commands.handle(new LogoutCommand(http.access(exchange), http.refresh(exchange)))).then(Mono.fromSupplier(() -> { http.clear(exchange); return ResponseEntity.noContent().<Void>build(); }));
    }
}
