package com.jvond.simubank.apis.authentication.application.features.revokeusersession;
import com.jvond.simubank.apis.authentication.application.dispatch.AuthenticationCommandDispatcher;
import com.jvond.simubank.apis.authentication.application.http.AuthenticationHttp;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.http.*;
import reactor.core.publisher.Mono;
@RestController
public final class RevokeUserSessionEndpoint {
    private final AuthenticationCommandDispatcher operations;
    private final AuthenticationHttp http;
    public RevokeUserSessionEndpoint(AuthenticationCommandDispatcher operations, AuthenticationHttp http) {
        this.operations = operations;
        this.http = http;
    }
    @DeleteMapping("/api/authentication/users/{userId}/sessions/{sessionId}")
    public Mono<ResponseEntity<Void>> execute(@PathVariable java.util.UUID userId, @PathVariable java.util.UUID sessionId, ServerWebExchange exchange) {
        return http.check(exchange, "admin-revoke").then(operations.handle(new RevokeUserSessionCommand(http.access(exchange), userId, sessionId))).thenReturn(ResponseEntity.noContent().build());
    }
}
