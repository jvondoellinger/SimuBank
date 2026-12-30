package com.jvond.simubank.apis.users.application.features.requestverification;
import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserStateException;
import com.jvond.simubank.apis.users.domain.exceptions.VerificationException;
import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import jakarta.validation.Valid;
@RestController
public final class RequestVerificationEndpoint {
    private final UserCommandDispatcher commands;

    public RequestVerificationEndpoint(UserCommandDispatcher commands) {
        this.commands = commands;
    }

    @PostMapping("/api/users/email-verifications")
    public Mono<ResponseEntity<RequestVerificationResponse>> execute(
        @Valid @RequestBody Mono<RequestVerificationRequest> request) {
        return request.flatMap(value -> {
            var issuance = commands.handle(RequestVerificationMapper.toCommand(value));
            if (value.email() == null) {
                return issuance
                    .map(expiry -> ResponseEntity.accepted().body(RequestVerificationMapper.toResponse(expiry)))
                    .defaultIfEmpty(ResponseEntity.notFound().build());
            }
            return issuance
                .onErrorResume(
                    error -> error instanceof InvalidUserStateException || error instanceof EmailDeliveryException
                        || (error instanceof VerificationException verification
                            && verification.getReason() == VerificationException.Reason.RATE_LIMITED),
                    error -> Mono.empty())
                .thenReturn(ResponseEntity.accepted().build());
        });
    }
}
