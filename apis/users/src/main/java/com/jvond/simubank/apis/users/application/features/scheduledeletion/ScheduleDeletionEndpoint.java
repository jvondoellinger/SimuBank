package com.jvond.simubank.apis.users.application.features.scheduledeletion;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import com.jvond.simubank.apis.users.application.services.UserAuthorization;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import jakarta.validation.Valid;

@RestController
public final class ScheduleDeletionEndpoint {
    private final UserCommandDispatcher commands;
    private final UserAuthorization authorization;

    public ScheduleDeletionEndpoint(UserCommandDispatcher commands, UserAuthorization authorization) {
        this.commands = commands;
        this.authorization = authorization;
    }

    @PostMapping("/api/users/deletion")
    public Mono<ResponseEntity<ScheduleDeletionResponse>> execute(
        @Valid @RequestBody Mono<ScheduleDeletionRequest> request) {
        return request
            .flatMap(value -> authorization.requireOwner(value.userId())
                .then(commands.handle(ScheduleDeletionMapper.toCommand(value))))
            .map(user -> ResponseEntity.accepted().body(ScheduleDeletionMapper.toResponse(user)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
