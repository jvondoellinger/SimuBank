package com.jvond.simubank.apis.accounts.application.features.getschedule;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.accounts.application.dispatch.AccountsQueryDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class GetScheduleEndpoint {
    private final AccountsQueryDispatcher dispatcher;
    private final CurrentActor actors;

    public GetScheduleEndpoint(AccountsQueryDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @GetMapping("/api/accounts/me/scheduled-payments/{id}")
    public Mono<ResponseEntity<GetScheduleResponse>> execute(@PathVariable UUID id) {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(GetScheduleMapper.toQuery(actor.userId(), id)))
            .map(value -> ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(GetScheduleMapper.toResponse(value)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
