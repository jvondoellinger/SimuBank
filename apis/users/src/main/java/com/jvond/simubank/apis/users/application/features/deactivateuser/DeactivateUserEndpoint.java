package com.jvond.simubank.apis.users.application.features.deactivateuser;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import com.jvond.simubank.apis.users.application.services.UserAuthorization;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import jakarta.validation.Valid;

@RestController
public final class DeactivateUserEndpoint {
    private final UserCommandDispatcher commands;
    private final UserAuthorization authorization;

    public DeactivateUserEndpoint(UserCommandDispatcher commands, UserAuthorization authorization) {
        this.commands = commands;
        this.authorization = authorization;
    }

    @PostMapping("/api/users/deactivate")
    public Mono<ResponseEntity<DeactivateUserResponse>> execute(
        @Valid @RequestBody Mono<DeactivateUserRequest> request) {
        return request
            .flatMap(value -> authorization.requireOwner(value.userId())
                .then(commands.handle(DeactivateUserMapper.toCommand(value))))
            .map(user -> ResponseEntity.ok(DeactivateUserMapper.toResponse(user)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
