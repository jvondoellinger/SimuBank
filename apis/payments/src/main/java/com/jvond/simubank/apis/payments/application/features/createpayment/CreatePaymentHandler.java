package com.jvond.simubank.apis.payments.application.features.createpayment;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.application.PaymentService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;

@Component
public final class CreatePaymentHandler implements CommandHandler<Payment> {
    private final PaymentService service;

    public CreatePaymentHandler(PaymentService service) {
        this.service = service;
    }

    @Override
    public Mono<Payment> handle(Command<Payment> input) {
        CreatePaymentCommand operation = (CreatePaymentCommand) input;
        return service.create(operation.userId(), operation.idempotencyKey(), operation.method(),
            operation.direction(), operation.amount(), operation.description());
    }
}
