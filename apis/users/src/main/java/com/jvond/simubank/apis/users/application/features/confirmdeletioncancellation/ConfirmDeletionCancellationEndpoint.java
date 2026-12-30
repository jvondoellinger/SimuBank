package com.jvond.simubank.apis.users.application.features.confirmdeletioncancellation;
import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
public final class ConfirmDeletionCancellationEndpoint {
    private final UserCommandDispatcher commands;

    public ConfirmDeletionCancellationEndpoint(UserCommandDispatcher commands) {
        this.commands = commands;
    }

    @PostMapping("/api/users/deletion/cancellation/confirm")
    public Mono<ResponseEntity<Void>> execute(@Valid @RequestBody ConfirmDeletionCancellationRequest request) {
        return commands.handle(ConfirmDeletionCancellationMapper.toCommand(request))
            .thenReturn(ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build());
    }
}
