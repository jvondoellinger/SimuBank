package com.jvond.simubank.apis.users.application.features.confirmpasswordrecovery;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
public final class ConfirmPasswordRecoveryEndpoint {
    private final UserCommandDispatcher commands;

    public ConfirmPasswordRecoveryEndpoint(UserCommandDispatcher commands) {
        this.commands = commands;
    }

    @PostMapping("/api/users/password-recovery/confirm")
    public Mono<ResponseEntity<Void>> execute(@Valid @RequestBody Mono<ConfirmPasswordRecoveryRequest> request) {
        return request.map(ConfirmPasswordRecoveryMapper::toCommand)
            .flatMap(commands::handle)
            .thenReturn(ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build());
    }
}
