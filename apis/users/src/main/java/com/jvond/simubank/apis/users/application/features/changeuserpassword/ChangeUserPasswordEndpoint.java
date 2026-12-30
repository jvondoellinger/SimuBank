package com.jvond.simubank.apis.users.application.features.changeuserpassword;
import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import com.jvond.simubank.apis.users.application.services.UserAuthorization;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;
@RestController
public final class ChangeUserPasswordEndpoint {
    private final UserCommandDispatcher commands;
    private final UserAuthorization authorization;

    public ChangeUserPasswordEndpoint(UserCommandDispatcher commands, UserAuthorization authorization) {
        this.commands = commands;
        this.authorization = authorization;
    }

    @PutMapping("/api/users/password")
    public Mono<ResponseEntity<ChangeUserPasswordResponse>> execute(
        @Valid @RequestBody Mono<ChangeUserPasswordRequest> request) {
        return request
            .flatMap(value -> authorization.requireOwner(value.userId())
                .then(commands.handle(ChangeUserPasswordMapper.toCommand(value))))
            .map(user -> ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ChangeUserPasswordMapper.toResponse(user)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
