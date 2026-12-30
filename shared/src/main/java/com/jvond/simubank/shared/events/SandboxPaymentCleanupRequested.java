package com.jvond.simubank.shared.events;

import java.time.Instant;
import java.util.UUID;

/** Detached sandbox references needed to cancel an unfinished provider operation after account erasure. */
public record SandboxPaymentCleanupRequested(UUID eventId, Instant occurredAt, String intentId, String sessionId)
    implements
        DomainEvent {
    @Override
    public String toString() {
        return "SandboxPaymentCleanupRequested[eventId=" + eventId + "]";
    }
}
