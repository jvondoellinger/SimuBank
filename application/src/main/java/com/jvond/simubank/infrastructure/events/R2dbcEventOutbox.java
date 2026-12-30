package com.jvond.simubank.infrastructure.events;

import com.jvond.simubank.infrastructure.events.r2dbc.R2dbcEventOutboxRepository;
import com.jvond.simubank.shared.events.DomainEvent;
import com.jvond.simubank.shared.events.DomainEvents;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.reactive.TransactionSynchronizationManager;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

@Component
final class R2dbcEventOutbox implements DomainEvents {
    private final R2dbcEventOutboxRepository database;
    private final ObjectMapper json;
    private final EventRegistry registry;
    private final OutboxProperties properties;

    R2dbcEventOutbox(R2dbcEventOutboxRepository database, ObjectMapper json, EventRegistry registry, OutboxProperties properties) {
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
            return database.append(event.eventId(), registry.name(event), json.writeValueAsString(event),
                    event.occurredAt());
        });
    }

    Mono<ClaimedEvent> claim() {
        UUID lease = UUID.randomUUID();
        return database.claim(lease, Instant.now().plus(properties.lease()))
                .map(row -> new ClaimedEvent(row.eventId(), row.eventType(), row.payload(), row.attempts(), lease));
    }

    Mono<Void> delivered(ClaimedEvent event) {
        return database.delivered(event.id(), event.lease());
    }

    Mono<Void> failed(ClaimedEvent event, String failure) {
        return database.failed(event.id(), event.lease(), Instant.now().plus(properties.retryDelay()),
                properties.maxAttempts(), failure);
    }

    @org.springframework.context.event.EventListener
    @org.springframework.core.annotation.Order(org.springframework.core.Ordered.LOWEST_PRECEDENCE)
    public void eraseUserEvents(com.jvond.simubank.shared.events.UserDeleted event) {
        String user = event.userId().toString();
        database.eraseOwned(event.eventId(), user)
                .then(database.eraseTransferParties(user))
                .then(database.countLeased(event.eventId(), user))
                .flatMap(pending -> pending > 0
                        ? Mono.error(new IllegalStateException("USER_EVENT_ERASURE_PENDING"))
                        : Mono.empty())
                .block(properties.operationTimeout());
    }

    record ClaimedEvent(UUID id, String type, String payload, int attempts, UUID lease) {
        @Override public String toString() { return "ClaimedEvent[id=" + id + ",type=" + type + "]"; }
    }
}
