package com.jvond.simubank.apis.users.application.features.updateuseremail;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;

@RestController
public final class UpdateUserEmailEndpoint {
    private final UserCommandDispatcher commands;
    public UpdateUserEmailEndpoint(UserCommandDispatcher commands) { this.commands = commands; }
    @PutMapping("/api/users/email")
    public Mono<ResponseEntity<UpdateUserEmailResponse>> execute(@Valid @RequestBody Mono<UpdateUserEmailRequest> request) {
        return request.map(UpdateUserEmailMapper::toCommand).flatMap(commands::handle)
                .map(user -> ResponseEntity.ok(UpdateUserEmailMapper.toResponse(user)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
