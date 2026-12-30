package com.jvond.simubank.apis.users.application.features.createuser;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
public final class CreateUserEndpoint {
    private final UserCommandDispatcher commands;

    public CreateUserEndpoint(UserCommandDispatcher commands) {
        this.commands = commands;
    }

    @PostMapping("/api/users")
    public Mono<ResponseEntity<CreateUserResponse>> execute(@Valid @RequestBody Mono<CreateUserRequest> request) {
        return request.map(CreateUserMapper::toCommand)
            .flatMap(commands::handle)
            .map(user -> ResponseEntity.created(java.net.URI.create("/api/users/" + user.getId()))
                .body(CreateUserMapper.toResponse(user)));
    }
}
