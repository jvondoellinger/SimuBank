package com.jvond.simubank.apis.users.application.features.updateuser;

import com.jvond.simubank.apis.users.application.features.dispatch.UserCommandDispatcher;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;

@RestController
public final class UpdateUserEndpoint {
    private final UserCommandDispatcher commands;
    public UpdateUserEndpoint(UserCommandDispatcher commands) { this.commands = commands; }
    @PutMapping("/api/users/{userId}")
    public Mono<ResponseEntity<UpdateUserResponse>> execute(@PathVariable UUID userId, @Valid @RequestBody Mono<UpdateUserRequest> request) {
        return request.map(body -> UpdateUserMapper.toCommand(userId, body)).flatMap(commands::handle)
                .map(user -> ResponseEntity.ok(UpdateUserMapper.toResponse(user)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
