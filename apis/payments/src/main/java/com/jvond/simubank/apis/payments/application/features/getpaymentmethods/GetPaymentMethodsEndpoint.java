package com.jvond.simubank.apis.payments.application.features.getpaymentmethods;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import java.util.Map;
import com.jvond.simubank.apis.payments.application.dispatch.PaymentsQueryDispatcher;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class GetPaymentMethodsEndpoint {
    private final PaymentsQueryDispatcher dispatcher;

    public GetPaymentMethodsEndpoint(PaymentsQueryDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @GetMapping("/api/payments/methods")
    public Mono<ResponseEntity<Map<Payment.Method, Boolean>>> execute() {
        return dispatcher.handle(GetPaymentMethodsMapper.toQuery()).map(ResponseEntity::ok);
    }
}
