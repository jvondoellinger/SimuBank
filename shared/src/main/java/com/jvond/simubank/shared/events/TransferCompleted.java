package com.jvond.simubank.shared.events;

import java.time.Instant;
import java.util.UUID;

public record TransferCompleted(
    UUID eventId,
    Instant occurredAt,
    UUID transferId,
    UUID sourceUserId,
    UUID destinationUserId,
    long amount) implements DomainEvent {
}
