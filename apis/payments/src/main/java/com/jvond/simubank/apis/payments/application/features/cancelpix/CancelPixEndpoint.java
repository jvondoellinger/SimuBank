package com.jvond.simubank.apis.payments.application.features.cancelpix;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.payments.application.dispatch.PaymentsCommandDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class CancelPixEndpoint {
    private final PaymentsCommandDispatcher dispatcher;
    private final CurrentActor actors;
    public CancelPixEndpoint(PaymentsCommandDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }
    @DeleteMapping("/api/payments/pix/{id}")
    public Mono<ResponseEntity<CancelPixResponse>> execute(@PathVariable UUID id) {
        return actors.current().flatMap(actor -> dispatcher.handle(CancelPixMapper.toCommand(actor.userId(), id)))
                .map(value -> ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(CancelPixMapper.toResponse(value)));
    }
}
