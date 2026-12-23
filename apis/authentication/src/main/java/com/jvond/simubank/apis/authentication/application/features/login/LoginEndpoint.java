package com.jvond.simubank.apis.authentication.application.features.login;
import com.jvond.simubank.apis.authentication.application.dispatch.AuthenticationCommandDispatcher;
import com.jvond.simubank.apis.authentication.application.http.AuthenticationHttp;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.http.*;
import reactor.core.publisher.Mono;

@RestController
public final class LoginEndpoint {
    private final AuthenticationCommandDispatcher commands;
    private final AuthenticationHttp http;
    public LoginEndpoint(AuthenticationCommandDispatcher commands, AuthenticationHttp http) {
        this.commands = commands;
        this.http = http;
    }
    @PostMapping("/api/authentication/login")
    public Mono<ResponseEntity<AuthenticationHttp.TokenTiming>> execute(@jakarta.validation.Valid @RequestBody LoginRequest request, ServerWebExchange exchange) {
        return http.check(exchange, "login").then(commands.handle(LoginMapper.toCommand(request))).map(tokens -> http.response(exchange, tokens));
    }
}
