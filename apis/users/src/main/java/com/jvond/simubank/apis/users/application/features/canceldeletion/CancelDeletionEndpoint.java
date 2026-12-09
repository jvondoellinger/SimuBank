package com.jvond.simubank.apis.users.application.features.canceldeletion;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;

@RestController
public final class CancelDeletionEndpoint {
    private final UserCommandDispatcher commands;
    public CancelDeletionEndpoint(UserCommandDispatcher commands) { this.commands = commands; }
    @DeleteMapping("/api/users/deletion")
    public Mono<ResponseEntity<CancelDeletionResponse>> execute(@RequestParam(name="id") UUID userId) {
        return commands.handle(CancelDeletionMapper.toCommand(new CancelDeletionRequest(userId)))
                .map(user -> ResponseEntity.ok(CancelDeletionMapper.toResponse(user)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}