package com.jvond.simubank.apis.accounts.application.features.getaccount;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.accounts.application.dispatch.AccountsQueryDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class GetAccountEndpoint {
    private final AccountsQueryDispatcher dispatcher;
    private final CurrentActor actors;

    public GetAccountEndpoint(AccountsQueryDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @GetMapping("/api/accounts/me")
    public Mono<ResponseEntity<GetAccountResponse>> execute() {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(GetAccountMapper.toQuery(actor.userId())))
            .map(value -> ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(GetAccountMapper.toResponse(value)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
