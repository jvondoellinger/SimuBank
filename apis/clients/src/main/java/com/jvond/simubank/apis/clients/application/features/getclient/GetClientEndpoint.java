package com.jvond.simubank.apis.clients.application.features.getclient;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.clients.application.dispatch.ClientsQueryDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class GetClientEndpoint {
    private final ClientsQueryDispatcher dispatcher;
    private final CurrentActor actors;

    public GetClientEndpoint(ClientsQueryDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @GetMapping("/api/clients/me")
    public Mono<ResponseEntity<GetClientResponse>> execute() {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(GetClientMapper.toQuery(actor.userId())))
            .map(value -> ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(GetClientMapper.toResponse(value)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
