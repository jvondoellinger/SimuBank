package com.jvond.simubank.apis.statements.application.features.liststatements;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.statements.application.dispatch.StatementsQueryDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class ListStatementsEndpoint {
    private final StatementsQueryDispatcher dispatcher;
    private final CurrentActor actors;

    public ListStatementsEndpoint(StatementsQueryDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @GetMapping("/api/statements")
    public Mono<ResponseEntity<ListStatementsResponse>> execute(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(ListStatementsMapper.toQuery(actor.userId(), page, size)))
            .map(value -> ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ListStatementsMapper.toResponse(value)));
    }
}
