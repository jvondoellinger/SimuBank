package com.jvond.simubank.apis.payments.application.features.processstripewebhook;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.payments.application.PaymentService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;

@Component
public final class ProcessStripeWebhookHandler implements CommandHandler<Void> {
    private final PaymentService service;

    public ProcessStripeWebhookHandler(PaymentService service) {
        this.service = service;
    }

    @Override
    public Mono<Void> handle(Command<Void> input) {
        ProcessStripeWebhookCommand operation = (ProcessStripeWebhookCommand) input;
        return service.webhook(operation.event());
    }
}
