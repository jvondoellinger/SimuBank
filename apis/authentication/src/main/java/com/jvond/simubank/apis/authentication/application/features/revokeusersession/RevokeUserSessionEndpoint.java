package com.jvond.simubank.apis.authentication.application.features.revokeusersession;
import com.jvond.simubank.apis.authentication.application.dispatch.AuthenticationCommandDispatcher;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.jvond.simubank.apis.authentication.domain.valueobjects.AuthenticationToken;
import org.springframework.http.*;
import reactor.core.publisher.Mono;
@RestController
public final class RevokeUserSessionEndpoint {
    private final AuthenticationCommandDispatcher operations;

    public RevokeUserSessionEndpoint(AuthenticationCommandDispatcher operations) {
        this.operations = operations;
    }

    @DeleteMapping("/api/authentication/users/{userId}/sessions/{sessionId}")
    public Mono<ResponseEntity<Void>> execute(
        @PathVariable java.util.UUID userId,
        @PathVariable java.util.UUID sessionId,
        @AuthenticationPrincipal AuthenticationToken token) {
        return operations.handle(new RevokeUserSessionCommand(token, userId, sessionId))
            .thenReturn(ResponseEntity.noContent().build());
    }
}
