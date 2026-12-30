package com.jvond.simubank.apis.users.application.features.requestpasswordrecovery;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
public final class RequestPasswordRecoveryEndpoint {
    private final UserCommandDispatcher commands;

    public RequestPasswordRecoveryEndpoint(UserCommandDispatcher commands) {
        this.commands = commands;
    }

    @PostMapping("/api/users/password-recovery")
    public Mono<ResponseEntity<Void>> execute(@Valid @RequestBody Mono<RequestPasswordRecoveryRequest> request) {
        return request.map(RequestPasswordRecoveryMapper::toCommand)
            .flatMap(commands::handle)
            .thenReturn(ResponseEntity.accepted().cacheControl(CacheControl.noStore()).build());
    }
}
