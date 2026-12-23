package com.jvond.simubank.apis.authentication.application.features.register;
import com.jvond.simubank.apis.authentication.application.dispatch.AuthenticationCommandDispatcher;
import com.jvond.simubank.apis.authentication.application.http.AuthenticationHttp;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.http.*;
import reactor.core.publisher.Mono;

@RestController
public final class RegisterEndpoint {
    private final AuthenticationCommandDispatcher commands;
    private final AuthenticationHttp http;
    public RegisterEndpoint(AuthenticationCommandDispatcher commands, AuthenticationHttp http) {
        this.commands = commands;
        this.http = http;
    }
    @PostMapping("/api/authentication/register")
    public Mono<ResponseEntity<RegisterResponse>> execute(@jakarta.validation.Valid @RequestBody RegisterRequest request, ServerWebExchange exchange) {
        return http.check(exchange, "register").then(commands.handle(RegisterMapper.toCommand(request))).map(result -> ResponseEntity.status(201).body(RegisterMapper.toResponse(result)));
    }
}
