package com.jvond.simubank.apis.users.application.features.scheduledeletion;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import jakarta.validation.Valid;

@RestController
public final class ScheduleDeletionEndpoint {
    private final UserCommandDispatcher commands;
    public ScheduleDeletionEndpoint(UserCommandDispatcher commands) { this.commands = commands; }
    @PostMapping("/api/users/deletion")
    public Mono<ResponseEntity<ScheduleDeletionResponse>> execute(@Valid @RequestBody Mono<ScheduleDeletionRequest> request) {
        return request.map(ScheduleDeletionMapper::toCommand).flatMap(commands::handle)
                .map(user -> ResponseEntity.accepted().body(ScheduleDeletionMapper.toResponse(user)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
