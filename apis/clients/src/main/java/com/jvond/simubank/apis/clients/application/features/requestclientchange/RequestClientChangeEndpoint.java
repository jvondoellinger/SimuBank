package com.jvond.simubank.apis.clients.application.features.requestclientchange;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.clients.application.dispatch.ClientsCommandDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class RequestClientChangeEndpoint {
    private final ClientsCommandDispatcher dispatcher;
    private final CurrentActor actors;

    public RequestClientChangeEndpoint(ClientsCommandDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @PostMapping("/api/clients/me/changes")
    public Mono<ResponseEntity<RequestClientChangeResponse>> execute(
        @RequestBody RequestClientChangeRequest request) {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(RequestClientChangeMapper.toCommand(actor.userId(), request)))
            .map(value -> ResponseEntity.status(HttpStatus.ACCEPTED)
                .cacheControl(CacheControl.noStore())
                .body(RequestClientChangeMapper.toResponse(value)));
    }
}
