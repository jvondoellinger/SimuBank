package com.jvond.simubank.apis.payments.application.dispatch;
import com.jvond.simubank.shared.observability.OperationTelemetry;

import com.jvond.simubank.apis.payments.application.features.createpayment.CreatePaymentCommand;
import com.jvond.simubank.apis.payments.application.features.createpayment.CreatePaymentHandler;
import com.jvond.simubank.apis.payments.application.features.refundpayment.RefundPaymentCommand;
import com.jvond.simubank.apis.payments.application.features.refundpayment.RefundPaymentHandler;
import com.jvond.simubank.apis.payments.application.features.processstripewebhook.ProcessStripeWebhookCommand;
import com.jvond.simubank.apis.payments.application.features.processstripewebhook.ProcessStripeWebhookHandler;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import com.jvond.simubank.shared.exceptions.CommandExecutionException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.payments.application.features.createpix.*;
import com.jvond.simubank.apis.payments.application.features.cancelpix.*;
import java.util.Map;

@Component
public final class PaymentsCommandDispatcher {
    private final Map<Class<?>, CommandHandler<?>> handlers;
    public PaymentsCommandDispatcher(CreatePaymentHandler handler0,
            RefundPaymentHandler handler1,
            ProcessStripeWebhookHandler handler2, CreatePixHandler createPix, CancelPixHandler cancelPix) {
        handlers = Map.ofEntries(Map.entry(CreatePixCommand.class, createPix),
                Map.entry(CancelPixCommand.class, cancelPix),
                Map.entry(CreatePaymentCommand.class, handler0),
                Map.entry(RefundPaymentCommand.class, handler1),
                Map.entry(ProcessStripeWebhookCommand.class, handler2));
    }
    @SuppressWarnings("unchecked")
    public <T> Mono<T> handle(Command<T> message) {
        return Mono.defer(() -> {
            if (message == null || !handlers.containsKey(message.getClass())) {
                return Mono.error(new CommandExecutionException("No registered command handler."));
            }
            return OperationTelemetry.measure("payments",
                    message.getClass().getSimpleName(), () -> ((CommandHandler<T>) handlers.get(message.getClass())).handle(message));
        });
    }
}
