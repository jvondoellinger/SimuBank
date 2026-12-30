package com.jvond.simubank.apis.payments.application.features.getpayment;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.payments.application.dispatch.PaymentsQueryDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class GetPaymentEndpoint {
    private final PaymentsQueryDispatcher dispatcher;
    private final CurrentActor actors;

    public GetPaymentEndpoint(PaymentsQueryDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @GetMapping("/api/payments/{id}")
    public Mono<ResponseEntity<GetPaymentResponse>> execute(@PathVariable UUID id) {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(GetPaymentMapper.toQuery(actor.userId(), id)))
            .map(value -> ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(GetPaymentMapper.toResponse(value)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
