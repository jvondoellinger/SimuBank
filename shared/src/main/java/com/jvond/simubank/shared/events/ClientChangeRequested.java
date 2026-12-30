package com.jvond.simubank.shared.events;

import java.time.Instant;
import java.util.UUID;

public record ClientChangeRequested(
    UUID eventId,
    Instant occurredAt,
    UUID requestId,
    UUID clientId,
    UUID userId,
    long contactVersion) implements DomainEvent {
}
