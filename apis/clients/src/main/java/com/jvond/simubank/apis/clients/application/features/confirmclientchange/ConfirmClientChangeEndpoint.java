package com.jvond.simubank.apis.clients.application.features.confirmclientchange;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.clients.application.dispatch.ClientsCommandDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class ConfirmClientChangeEndpoint {
    private final ClientsCommandDispatcher dispatcher;
    private final CurrentActor actors;

    public ConfirmClientChangeEndpoint(ClientsCommandDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @PostMapping("/api/clients/me/changes/{id}/confirm")
    public Mono<ResponseEntity<Void>> execute(
        @PathVariable UUID id,
        @RequestBody ConfirmClientChangeRequest request) {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(ConfirmClientChangeMapper.toCommand(actor.userId(), id, request)))
            .thenReturn(ResponseEntity.noContent().build());
    }
}
