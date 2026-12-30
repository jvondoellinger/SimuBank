package com.jvond.simubank.infrastructure.events.r2dbc;

import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table(name = "domain_event_outbox", schema = "simubank")
public record OutboxRow(
	@Id UUID eventId,
	String eventType,
	String payload,
	int attempts
) {

	@Override
	public String toString() {
		return "OutboxRow[redacted]";
	}
}
