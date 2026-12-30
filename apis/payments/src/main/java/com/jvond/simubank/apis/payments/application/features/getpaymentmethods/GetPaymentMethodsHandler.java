package com.jvond.simubank.apis.payments.application.features.getpaymentmethods;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import java.util.Map;
import com.jvond.simubank.apis.payments.application.PaymentService;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;

@Component
public final class GetPaymentMethodsHandler implements QueryHandler<Map<Payment.Method, Boolean>> {
    private final PaymentService service;

    public GetPaymentMethodsHandler(PaymentService service) {
        this.service = service;
    }

    @Override
    public Mono<Map<Payment.Method, Boolean>> handle(Query<Map<Payment.Method, Boolean>> input) {
        GetPaymentMethodsQuery operation = (GetPaymentMethodsQuery) input;
        return Mono.fromSupplier(service::methods);
    }
}
