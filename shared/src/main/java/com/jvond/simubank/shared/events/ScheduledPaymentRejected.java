package com.jvond.simubank.shared.events;

import java.time.Instant;
import java.util.UUID;

public record ScheduledPaymentRejected(
    UUID eventId,
    Instant occurredAt,
    UUID scheduleId,
    UUID userId,
    String reason) implements DomainEvent {
}
