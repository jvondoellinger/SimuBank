package com.jvond.simubank.apis.users.application.features.requestdeletioncancellation;
import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
public final class RequestDeletionCancellationEndpoint {
    private final UserCommandDispatcher commands;

    public RequestDeletionCancellationEndpoint(UserCommandDispatcher commands) {
        this.commands = commands;
    }

    @PostMapping("/api/users/deletion/cancellation")
    public Mono<ResponseEntity<Void>> execute(@Valid @RequestBody RequestDeletionCancellationRequest request) {
        return commands.handle(RequestDeletionCancellationMapper.toCommand(request))
            .thenReturn(ResponseEntity.accepted().cacheControl(CacheControl.noStore()).build());
    }
}
