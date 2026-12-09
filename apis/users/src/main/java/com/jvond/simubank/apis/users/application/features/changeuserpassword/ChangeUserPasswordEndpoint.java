package com.jvond.simubank.apis.users.application.features.changeuserpassword;
import com.jvond.simubank.apis.users.application.features.dispatch.UserCommandDispatcher;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;
@RestController
public final class ChangeUserPasswordEndpoint {
    private final UserCommandDispatcher commands;
    public ChangeUserPasswordEndpoint(UserCommandDispatcher commands) { this.commands = commands; }
    @PutMapping("/api/users/{userId}/password")
    public Mono<ResponseEntity<ChangeUserPasswordResponse>> execute(@PathVariable UUID userId,
            @Valid @RequestBody Mono<ChangeUserPasswordRequest> request) {
        return request.map(body -> ChangeUserPasswordMapper.toCommand(userId, body)).flatMap(commands::handle)
                .map(user -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ChangeUserPasswordMapper.toResponse(user)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
