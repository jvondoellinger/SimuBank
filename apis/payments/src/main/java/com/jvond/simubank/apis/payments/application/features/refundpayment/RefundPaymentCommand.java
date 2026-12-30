package com.jvond.simubank.apis.payments.application.features.refundpayment;

import java.util.UUID;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.commands.Command;

public record RefundPaymentCommand(UUID userId, UUID id) implements Command<Payment> {
    @Override
    public String toString() {
        return "RefundPaymentCommand[redacted]";
    }
}
