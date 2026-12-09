package com.jvond.simubank.apis.users.application.features.scheduledeletion;

import com.jvond.simubank.apis.users.application.features.dispatch.UserCommandDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;

@RestController
public final class ScheduleDeletionEndpoint {
    private final UserCommandDispatcher commands;
    public ScheduleDeletionEndpoint(UserCommandDispatcher commands) { this.commands = commands; }
    @PostMapping("/api/users/{userId}/deletion")
    public Mono<ResponseEntity<ScheduleDeletionResponse>> execute(@PathVariable UUID userId) {
        return commands.handle(ScheduleDeletionMapper.toCommand(new ScheduleDeletionRequest(userId)))
                .map(user -> ResponseEntity.accepted().body(ScheduleDeletionMapper.toResponse(user)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
