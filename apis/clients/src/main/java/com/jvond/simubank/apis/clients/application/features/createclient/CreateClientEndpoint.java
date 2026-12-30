package com.jvond.simubank.apis.clients.application.features.createclient;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.clients.application.dispatch.ClientsCommandDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class CreateClientEndpoint {
    private final ClientsCommandDispatcher dispatcher;
    private final CurrentActor actors;

    public CreateClientEndpoint(ClientsCommandDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @PostMapping("/api/clients")
    public Mono<ResponseEntity<CreateClientResponse>> execute(@RequestBody CreateClientRequest request) {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(CreateClientMapper.toCommand(actor.userId(), request)))
            .map(value -> ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(CreateClientMapper.toResponse(value)));
    }
}
