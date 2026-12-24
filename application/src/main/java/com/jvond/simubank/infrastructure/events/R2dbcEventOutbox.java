package com.jvond.simubank.infrastructure.events;

import com.jvond.simubank.shared.events.DomainEvent;
import com.jvond.simubank.shared.events.DomainEvents;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.reactive.TransactionSynchronizationManager;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.UUID;

@Component
final class R2dbcEventOutbox implements DomainEvents {
    private final DatabaseClient database;
    private final ObjectMapper json;
    private final EventRegistry registry;
    private final OutboxProperties properties;

    R2dbcEventOutbox(DatabaseClient database, ObjectMapper json, EventRegistry registry, OutboxProperties properties) {
        this.database = database;
        this.json = json;
        this.registry = registry;
        this.properties = properties;
    }

    @Override public Mono<Void> publish(DomainEvent event) {
        return TransactionSynchronizationManager.forCurrentTransaction().flatMap(transaction -> {
            if (!transaction.isActualTransactionActive()) {
                return Mono.error(new IllegalStateException("Domain events require a business transaction."));
            }
            return database.sql("""
                    INSERT INTO simubank.domain_event_outbox(event_id,event_type,payload,occurred_at)
                    VALUES (:id,:type,CAST(:payload AS jsonb),:occurred)
                    """)
                    .bind("id", event.eventId()).bind("type", registry.name(event))
                    .bind("payload", json.writeValueAsString(event))
                    .bind("occurred", event.occurredAt().atOffset(java.time.ZoneOffset.UTC))
                    .fetch().rowsUpdated().then();
        });
    }

    Mono<ClaimedEvent> claim() {
        UUID lease = UUID.randomUUID();
        return database.sql("""
                WITH candidate AS (
                    SELECT event_id FROM simubank.domain_event_outbox
                    WHERE delivered_at IS NULL AND failed_at IS NULL AND available_at <= now()
                      AND (lease_until IS NULL OR lease_until <= now())
                    ORDER BY occurred_at,event_id LIMIT 1 FOR UPDATE SKIP LOCKED
                )
                UPDATE simubank.domain_event_outbox e
                SET lease_token=:lease, lease_until=:deadline, attempts=attempts+1
                FROM candidate c WHERE e.event_id=c.event_id
                RETURNING e.event_id,e.event_type,e.payload::text AS payload,e.attempts
                """).bind("lease", lease)
                .bind("deadline", OffsetDateTime.now(java.time.ZoneOffset.UTC).plus(properties.lease()))
                .map((row, metadata) -> new ClaimedEvent(row.get("event_id", UUID.class),
                        row.get("event_type", String.class), row.get("payload", String.class),
                        row.get("attempts", Integer.class), lease)).one();
    }

    Mono<Void> delivered(ClaimedEvent event) {
        return database.sql("""
                UPDATE simubank.domain_event_outbox SET delivered_at=now(), lease_token=NULL, lease_until=NULL
                WHERE event_id=:id AND lease_token=:lease AND delivered_at IS NULL
                """).bind("id", event.id()).bind("lease", event.lease()).fetch().rowsUpdated().then();
    }

    Mono<Void> failed(ClaimedEvent event, String failure) {
        return database.sql("""
                UPDATE simubank.domain_event_outbox
                SET available_at=:retry, failed_at=CASE WHEN attempts>=:max THEN now() ELSE NULL END,
                    last_failure=:failure, lease_token=NULL, lease_until=NULL
                WHERE event_id=:id AND lease_token=:lease AND delivered_at IS NULL
                """).bind("retry", OffsetDateTime.now(java.time.ZoneOffset.UTC).plus(properties.retryDelay()))
                .bind("max", properties.maxAttempts()).bind("failure", failure)
                .bind("id", event.id()).bind("lease", event.lease()).fetch().rowsUpdated().then();
    }

    record ClaimedEvent(UUID id, String type, String payload, int attempts, UUID lease) {
        @Override public String toString() { return "ClaimedEvent[id=" + id + ",type=" + type + "]"; }
    }
}
