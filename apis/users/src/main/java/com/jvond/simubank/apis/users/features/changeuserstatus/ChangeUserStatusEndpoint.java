package com.jvond.simubank.apis.users.features.changeuserstatus;

import com.jvond.simubank.apis.users.features.dispatch.UserCommandDispatcher;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;

@RestController
public final class ChangeUserStatusEndpoint {
    private final UserCommandDispatcher commands;
    public ChangeUserStatusEndpoint(UserCommandDispatcher commands) { this.commands = commands; }
    @PatchMapping("/api/users/{userId}/status")
    public Mono<ResponseEntity<ChangeUserStatusResponse>> execute(@PathVariable UUID userId, @Valid @RequestBody Mono<ChangeUserStatusRequest> request) {
        return request.map(body -> ChangeUserStatusMapper.toCommand(userId, body)).flatMap(commands::handle)
                .map(user -> ResponseEntity.ok(ChangeUserStatusMapper.toResponse(user)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
