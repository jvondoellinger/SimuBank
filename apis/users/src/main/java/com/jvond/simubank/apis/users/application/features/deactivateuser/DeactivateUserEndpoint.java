package com.jvond.simubank.apis.users.application.features.deactivateuser;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import jakarta.validation.Valid;

@RestController
public final class DeactivateUserEndpoint {
    private final UserCommandDispatcher commands;
    public DeactivateUserEndpoint(UserCommandDispatcher commands) { this.commands = commands; }
    @PostMapping("/api/users/deactivate")
    public Mono<ResponseEntity<DeactivateUserResponse>> execute(@Valid @RequestBody Mono<DeactivateUserRequest> request) {
        return request.map(DeactivateUserMapper::toCommand).flatMap(commands::handle)
                .map(user -> ResponseEntity.ok(DeactivateUserMapper.toResponse(user)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
