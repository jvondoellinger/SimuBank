package com.jvond.simubank.apis.payments.application.features.refundpayment;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.application.PaymentService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;

@Component
public final class RefundPaymentHandler implements CommandHandler<Payment> {
    private final PaymentService service;

    public RefundPaymentHandler(PaymentService service) {
        this.service = service;
    }

    @Override
    public Mono<Payment> handle(Command<Payment> input) {
        RefundPaymentCommand operation = (RefundPaymentCommand) input;
        return service.requestRefund(operation.userId(), operation.id());
    }
}
