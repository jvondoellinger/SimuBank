package com.jvond.simubank.apis.authentication.application.features.listusersessions;
import com.jvond.simubank.apis.authentication.application.dispatch.AuthenticationQueryDispatcher;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.jvond.simubank.apis.authentication.domain.valueobjects.AuthenticationToken;
import org.springframework.http.*;
import reactor.core.publisher.Mono;
@RestController
public final class ListUserSessionsEndpoint {
    private final AuthenticationQueryDispatcher operations;

    public ListUserSessionsEndpoint(AuthenticationQueryDispatcher operations) {
        this.operations = operations;
    }

    @GetMapping("/api/authentication/users/{userId}/sessions")
    public Mono<ResponseEntity<java.util.List<AuthenticationService.SessionView>>> execute(
        @PathVariable java.util.UUID userId,
        @AuthenticationPrincipal AuthenticationToken token) {
        return operations.handle(new ListUserSessionsQuery(token, userId))
            .map(list -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(list));
    }
}
