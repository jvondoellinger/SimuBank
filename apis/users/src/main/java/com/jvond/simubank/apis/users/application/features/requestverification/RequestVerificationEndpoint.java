package com.jvond.simubank.apis.users.application.features.requestverification;
import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import jakarta.validation.Valid;
@RestController
public final class RequestVerificationEndpoint {
    private final UserCommandDispatcher commands;
    public RequestVerificationEndpoint(UserCommandDispatcher commands) { this.commands = commands; }
    @PostMapping("/api/users/email-verifications")
    public Mono<ResponseEntity<RequestVerificationResponse>> execute(@Valid @RequestBody Mono<RequestVerificationRequest> request) {
        return request.map(RequestVerificationMapper::toCommand).flatMap(commands::handle)
                .map(expiry -> ResponseEntity.accepted().body(RequestVerificationMapper.toResponse(expiry)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
