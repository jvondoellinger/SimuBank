package com.jvond.simubank.apis.payments.application.features.createpayment;

import java.util.UUID;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.commands.Command;

public record CreatePaymentCommand(
    UUID userId,
    UUID idempotencyKey,
    Payment.Method method,
    Payment.Direction direction,
    long amount,
    String description) implements Command<Payment> {
    @Override
    public String toString() {
        return "CreatePaymentCommand[redacted]";
    }
}
