package com.jvond.simubank.shared.events;

import java.time.Instant;
import java.util.UUID;

/** Stable identifier and occurrence time for a domain event. */
public interface DomainEvent {
    UUID eventId();

    Instant occurredAt();
}
