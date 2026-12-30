package com.jvond.simubank.shared.events;

import java.time.Instant;
import java.util.UUID;

public record ClientCreated(
	UUID eventId,
	Instant occurredAt,
	UUID clientId,
	UUID userId
) implements DomainEvent {
}
