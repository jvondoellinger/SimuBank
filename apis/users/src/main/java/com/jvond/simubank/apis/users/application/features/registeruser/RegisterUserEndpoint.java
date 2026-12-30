package com.jvond.simubank.apis.users.application.features.registeruser;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import com.jvond.simubank.apis.users.application.features.createuser.CreateUserRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
public final class RegisterUserEndpoint {
    private final UserCommandDispatcher commands;

    public RegisterUserEndpoint(UserCommandDispatcher commands) {
        this.commands = commands;
    }

    @PostMapping("/api/users/register")
    public Mono<ResponseEntity<RegisterUserResponse>> execute(@Valid @RequestBody CreateUserRequest request) {
        return commands.handle(new RegisterUserCommand(request.email(), request.displayName(), request.password()))
            .map(result -> ResponseEntity.status(201).body(result));
    }
}
