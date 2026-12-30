package com.jvond.simubank.shared.events;

import com.jvond.simubank.shared.payments.PaymentMethod;
import java.time.Instant;
import java.util.UUID;

public record ScheduledPaymentDue(
    UUID eventId,
    Instant occurredAt,
    UUID scheduleId,
    UUID userId,
    PaymentMethod method,
    UUID destinationAccount,
    long amount,
    String description) implements DomainEvent {
    @Override
    public String toString() {
        return "ScheduledPaymentDue[id=" + scheduleId + ",method=" + method + "]";
    }
}
