package com.jvond.simubank.apis.payments.application.features.refundpayment;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.payments.application.dispatch.PaymentsCommandDispatcher;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class RefundPaymentEndpoint {
    private final PaymentsCommandDispatcher dispatcher;
    private final CurrentActor actors;

    public RefundPaymentEndpoint(PaymentsCommandDispatcher dispatcher, CurrentActor actors) {
        this.dispatcher = dispatcher;
        this.actors = actors;
    }

    @PostMapping("/api/payments/{id}/refund")
    public Mono<ResponseEntity<RefundPaymentResponse>> execute(@PathVariable UUID id) {
        return actors.current()
            .flatMap(actor -> dispatcher.handle(RefundPaymentMapper.toCommand(actor.userId(), id)))
            .map(value -> ResponseEntity.accepted()
                .cacheControl(CacheControl.noStore())
                .body(RefundPaymentMapper.toResponse(value)));
    }
}
