package com.jvond.simubank.apis.payments.application.features.getpayment;

import java.util.UUID;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import java.time.Instant;
public record GetPaymentResponse(UUID id, Payment.Method method, String actualMethod, Payment.Direction direction, long amount, String description, Payment.Status status, String actionUrl, long refundedAmount, Instant createdAt, Instant updatedAt, String currency,
        String copyPaste, String qrCodeUrl, Instant expiresAt) {
    @Override public String toString() { return "GetPaymentResponse[redacted]"; }
}
