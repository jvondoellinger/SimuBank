package com.jvond.simubank.apis.payments.application.features.createpix;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.payments.application.dispatch.PaymentsCommandDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class CreatePixEndpoint {
    private final PaymentsCommandDispatcher dispatcher;
    private final CurrentActor actors;
    public CreatePixEndpoint(PaymentsCommandDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }
    @PostMapping("/api/payments/pix")
    public Mono<ResponseEntity<CreatePixResponse>> execute(@RequestBody CreatePixRequest request) {
        return actors.current().flatMap(actor -> dispatcher.handle(CreatePixMapper.toCommand(actor.userId(), request)))
                .map(value -> ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(CreatePixMapper.toResponse(value)));
    }
}
