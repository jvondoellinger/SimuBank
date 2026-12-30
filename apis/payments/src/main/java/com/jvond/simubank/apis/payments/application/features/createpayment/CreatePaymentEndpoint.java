package com.jvond.simubank.apis.payments.application.features.createpayment;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.payments.application.dispatch.PaymentsCommandDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class CreatePaymentEndpoint {
    private final PaymentsCommandDispatcher dispatcher;
    private final CurrentActor actors;

    public CreatePaymentEndpoint(PaymentsCommandDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @PostMapping("/api/payments")
    public Mono<ResponseEntity<CreatePaymentResponse>> execute(@RequestBody CreatePaymentRequest request) {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(CreatePaymentMapper.toCommand(actor.userId(), request)))
            .map(value -> ResponseEntity.accepted()
                .cacheControl(CacheControl.noStore())
                .body(CreatePaymentMapper.toResponse(value)));
    }
}
