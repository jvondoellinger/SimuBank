package com.jvond.simubank.apis.users.application.features.requestverification;
import com.jvond.simubank.apis.users.application.features.dispatch.UserCommandDispatcher;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;
@RestController
public final class RequestVerificationEndpoint {
    private final UserCommandDispatcher commands;
    public RequestVerificationEndpoint(UserCommandDispatcher commands) { this.commands = commands; }
    @PostMapping("/api/users/{userId}/email-verifications")
    public Mono<ResponseEntity<RequestVerificationResponse>> execute(@PathVariable UUID userId) {
        return commands.handle(RequestVerificationMapper.toCommand(new RequestVerificationRequest(userId)))
                .map(expiry -> ResponseEntity.accepted().body(RequestVerificationMapper.toResponse(expiry)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
