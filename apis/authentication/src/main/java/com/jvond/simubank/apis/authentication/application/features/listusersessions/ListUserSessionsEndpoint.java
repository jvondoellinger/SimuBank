package com.jvond.simubank.apis.authentication.application.features.listusersessions;
import com.jvond.simubank.apis.authentication.application.dispatch.AuthenticationQueryDispatcher;
import com.jvond.simubank.apis.authentication.application.http.AuthenticationHttp;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.http.*;
import reactor.core.publisher.Mono;
@RestController
public final class ListUserSessionsEndpoint {
    private final AuthenticationQueryDispatcher operations;
    private final AuthenticationHttp http;
    public ListUserSessionsEndpoint(AuthenticationQueryDispatcher operations, AuthenticationHttp http) {
        this.operations = operations;
        this.http = http;
    }
    @GetMapping("/api/authentication/users/{userId}/sessions")
    public Mono<ResponseEntity<java.util.List<AuthenticationService.SessionView>>> execute(@PathVariable java.util.UUID userId, ServerWebExchange exchange) {
        return operations.handle(new ListUserSessionsQuery(http.access(exchange), userId)).map(list -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(list));
    }
}
