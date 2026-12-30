package com.jvond.simubank.apis.payments.application.features.refundpayment;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

public record RefundPaymentResponse(
        UUID id,
        Payment.Method method,
        String actualMethod,
        Payment.Direction direction,
        long amount,
        String description,
        Payment.Status status,
        String actionUrl,
        long refundedAmount,
        Instant createdAt,
        Instant updatedAt,
        Currency currency) {
    @Override public String toString() { return "RefundPaymentResponse[redacted]"; }
}
