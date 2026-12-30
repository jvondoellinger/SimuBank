package com.jvond.simubank.apis.users.application.features.blockuser;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import jakarta.validation.Valid;

@RestController
public final class BlockUserEndpoint {
    private final UserCommandDispatcher commands;

    public BlockUserEndpoint(UserCommandDispatcher commands) {
        this.commands = commands;
    }

    @PostMapping("/api/users/block")
    public Mono<ResponseEntity<BlockUserResponse>> execute(@Valid @RequestBody Mono<BlockUserRequest> request) {
        return request.map(BlockUserMapper::toCommand)
            .flatMap(commands::handle)
            .map(user -> ResponseEntity.ok(BlockUserMapper.toResponse(user)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
