package com.jvond.simubank.apis.statements.application.features.getstatementhistory;

import java.util.UUID;
import reactor.core.publisher.Mono;
import java.util.List;
import com.jvond.simubank.apis.statements.application.dispatch.StatementsQueryDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class GetStatementHistoryEndpoint {
    private final StatementsQueryDispatcher dispatcher;
    private final CurrentActor actors;

    public GetStatementHistoryEndpoint(StatementsQueryDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @GetMapping("/api/statements/{reference}/history")
    public Mono<ResponseEntity<List<GetStatementHistoryResponse>>> execute(@PathVariable UUID reference) {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(GetStatementHistoryMapper.toQuery(actor.userId(), reference)))
            .map(items -> items.isEmpty()
                ? ResponseEntity.notFound().build()
                : ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .body(GetStatementHistoryMapper.toResponse(items)));
    }
}
