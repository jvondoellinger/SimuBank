package com.jvond.simubank.apis.payments.application.features.createpayment;

import java.util.UUID;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
public record CreatePaymentRequest(
    UUID idempotencyKey,
    Payment.Method method,
    Payment.Direction direction,
    long amount,
    String description) {
    @Override
    public String toString() {
        return "CreatePaymentRequest[redacted]";
    }
}
