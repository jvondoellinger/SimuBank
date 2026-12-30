package com.jvond.simubank.apis.payments.application.features.getpayment;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.application.PaymentService;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;

@Component
public final class GetPaymentHandler implements QueryHandler<Payment> {
    private final PaymentService service;

    public GetPaymentHandler(PaymentService service) {
        this.service = service;
    }

    @Override
    public Mono<Payment> handle(Query<Payment> input) {
        GetPaymentQuery operation = (GetPaymentQuery) input;
        return service.get(operation.userId(), operation.id());
    }
}
