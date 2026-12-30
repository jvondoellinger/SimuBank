package com.jvond.simubank.apis.accounts.application.features.listschedules;

import reactor.core.publisher.Mono;
import java.util.List;
import com.jvond.simubank.apis.accounts.application.dispatch.AccountsQueryDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class ListSchedulesEndpoint {
    private final AccountsQueryDispatcher dispatcher;
    private final CurrentActor actors;

    public ListSchedulesEndpoint(AccountsQueryDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @GetMapping("/api/accounts/me/scheduled-payments")
    public Mono<ResponseEntity<List<ListSchedulesResponse>>> execute(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(ListSchedulesMapper.toQuery(actor.userId(), page, size)))
            .map(value -> ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ListSchedulesMapper.toResponse(value)));
    }
}
