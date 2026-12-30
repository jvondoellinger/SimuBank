package com.jvond.simubank.shared.events;

import com.jvond.simubank.shared.payments.PaymentDirection;
import com.jvond.simubank.shared.payments.PaymentMethod;
import com.jvond.simubank.shared.payments.PaymentStatus;
import java.time.Instant;
import java.util.UUID;

public record PaymentStatusChanged(
        UUID eventId,
        Instant occurredAt,
        UUID paymentId,
        UUID userId,
        PaymentMethod method,
        String actualMethod,
        PaymentDirection direction,
        long amount,
        long refundedAmount,
        PaymentStatus status,
        long version,
        Instant createdAt,
        String description) implements DomainEvent {

    @Override
    public String toString() {
        return "PaymentStatusChanged[eventId=" + eventId + ",status=" + status + "]";
    }
}
