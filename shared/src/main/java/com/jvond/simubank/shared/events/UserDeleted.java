package com.jvond.simubank.shared.events;

import java.time.Instant;
import java.util.UUID;

public record UserDeleted(
	UUID eventId,
	Instant occurredAt,
	UUID userId
) implements DomainEvent {
}
