package com.jvond.simubank.apis.users.application.features.unblockuser;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import jakarta.validation.Valid;

@RestController
public final class UnblockUserEndpoint {
    private final UserCommandDispatcher commands;

    public UnblockUserEndpoint(UserCommandDispatcher commands) {
        this.commands = commands;
    }

    @PostMapping("/api/users/unblock")
    public Mono<ResponseEntity<UnblockUserResponse>> execute(
        @Valid @RequestBody Mono<UnblockUserRequest> request) {
        return request.map(UnblockUserMapper::toCommand)
            .flatMap(commands::handle)
            .map(user -> ResponseEntity.ok(UnblockUserMapper.toResponse(user)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
