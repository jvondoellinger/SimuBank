package com.jvond.simubank.apis.accounts.application.features.createschedule;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.accounts.application.dispatch.AccountsCommandDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class CreateScheduleEndpoint {
    private final AccountsCommandDispatcher dispatcher;
    private final CurrentActor actors;

    public CreateScheduleEndpoint(AccountsCommandDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @PostMapping("/api/accounts/me/scheduled-payments")
    public Mono<ResponseEntity<CreateScheduleResponse>> execute(@RequestBody CreateScheduleRequest request) {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(CreateScheduleMapper.toCommand(actor.userId(), request)))
            .map(value -> ResponseEntity.status(HttpStatus.CREATED).body(CreateScheduleMapper.toResponse(value)));
    }
}
