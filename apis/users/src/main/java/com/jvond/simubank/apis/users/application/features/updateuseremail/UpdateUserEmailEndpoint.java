package com.jvond.simubank.apis.users.application.features.updateuseremail;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import com.jvond.simubank.apis.users.application.services.UserAuthorization;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;

@RestController
public final class UpdateUserEmailEndpoint {
    private final UserCommandDispatcher commands;
    private final UserAuthorization authorization;

    public UpdateUserEmailEndpoint(UserCommandDispatcher commands, UserAuthorization authorization) {
        this.commands = commands;
        this.authorization = authorization;
    }

    @PutMapping("/api/users/email")
    public Mono<ResponseEntity<UpdateUserEmailResponse>> execute(
        @Valid @RequestBody Mono<UpdateUserEmailRequest> request) {
        return request
            .flatMap(value -> authorization.requireOwner(value.userId())
                .then(commands.handle(UpdateUserEmailMapper.toCommand(value))))
            .map(user -> ResponseEntity.ok(UpdateUserEmailMapper.toResponse(user)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
