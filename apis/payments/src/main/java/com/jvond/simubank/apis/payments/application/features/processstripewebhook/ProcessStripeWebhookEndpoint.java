package com.jvond.simubank.apis.payments.application.features.processstripewebhook;

import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import com.jvond.simubank.apis.payments.application.dispatch.PaymentsCommandDispatcher;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class ProcessStripeWebhookEndpoint {
    private final PaymentsCommandDispatcher dispatcher;
    public ProcessStripeWebhookEndpoint(PaymentsCommandDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }
    @PostMapping("/internal/payments/stripe/webhook")
    public Mono<ResponseEntity<Void>> execute(@RequestBody JsonNode raw) {
        return Mono.defer(() -> dispatcher.handle(ProcessStripeWebhookMapper.toCommand(raw)))
                .thenReturn(ResponseEntity.noContent().build());
    }
}
