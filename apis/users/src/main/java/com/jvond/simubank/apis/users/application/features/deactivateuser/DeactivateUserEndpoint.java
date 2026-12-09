package com.jvond.simubank.apis.users.application.features.deactivateuser;

import com.jvond.simubank.apis.users.application.features.dispatch.UserCommandDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;

@RestController
public final class DeactivateUserEndpoint {
    private final UserCommandDispatcher commands;
    public DeactivateUserEndpoint(UserCommandDispatcher commands) { this.commands = commands; }
    @PostMapping("/api/users/{userId}/deactivate")
    public Mono<ResponseEntity<DeactivateUserResponse>> execute(@PathVariable UUID userId) {
        return commands.handle(DeactivateUserMapper.toCommand(new DeactivateUserRequest(userId)))
                .map(user -> ResponseEntity.ok(DeactivateUserMapper.toResponse(user)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
