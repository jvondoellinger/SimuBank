package com.jvond.simubank.apis.users.application.features.unblockuser;

import com.jvond.simubank.apis.users.application.features.dispatch.UserCommandDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;

@RestController
public final class UnblockUserEndpoint {
    private final UserCommandDispatcher commands;
    public UnblockUserEndpoint(UserCommandDispatcher commands) { this.commands = commands; }
    @PostMapping("/api/users/{userId}/unblock")
    public Mono<ResponseEntity<UnblockUserResponse>> execute(@PathVariable UUID userId) {
        return commands.handle(UnblockUserMapper.toCommand(new UnblockUserRequest(userId)))
                .map(user -> ResponseEntity.ok(UnblockUserMapper.toResponse(user)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
