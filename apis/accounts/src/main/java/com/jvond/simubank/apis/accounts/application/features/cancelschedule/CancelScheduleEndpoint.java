package com.jvond.simubank.apis.accounts.application.features.cancelschedule;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.accounts.application.dispatch.AccountsCommandDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class CancelScheduleEndpoint {
    private final AccountsCommandDispatcher dispatcher;
    private final CurrentActor actors;

    public CancelScheduleEndpoint(AccountsCommandDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @DeleteMapping("/api/accounts/me/scheduled-payments/{id}")
    public Mono<ResponseEntity<Void>> execute(@PathVariable UUID id) {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(CancelScheduleMapper.toCommand(actor.userId(), id)))
            .thenReturn(ResponseEntity.noContent().build());
    }
}
