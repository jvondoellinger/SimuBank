package com.jvond.simubank.apis.accounts.application.features.transfer;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.accounts.application.dispatch.AccountsCommandDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class TransferEndpoint {
    private final AccountsCommandDispatcher dispatcher;
    private final CurrentActor actors;

    public TransferEndpoint(AccountsCommandDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @PostMapping("/api/accounts/me/transfers")
    public Mono<ResponseEntity<TransferResponse>> execute(@RequestBody TransferRequest request) {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(TransferMapper.toCommand(actor.userId(), request)))
            .map(value -> ResponseEntity.ok(TransferMapper.toResponse(value)));
    }
}
