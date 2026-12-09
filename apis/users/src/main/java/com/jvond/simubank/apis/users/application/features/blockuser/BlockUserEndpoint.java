package com.jvond.simubank.apis.users.application.features.blockuser;

import com.jvond.simubank.apis.users.application.features.dispatch.UserCommandDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;

@RestController
public final class BlockUserEndpoint {
    private final UserCommandDispatcher commands;
    public BlockUserEndpoint(UserCommandDispatcher commands) { this.commands = commands; }
    @PostMapping("/api/users/{userId}/block")
    public Mono<ResponseEntity<BlockUserResponse>> execute(@PathVariable UUID userId) {
        return commands.handle(BlockUserMapper.toCommand(new BlockUserRequest(userId)))
                .map(user -> ResponseEntity.ok(BlockUserMapper.toResponse(user)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
