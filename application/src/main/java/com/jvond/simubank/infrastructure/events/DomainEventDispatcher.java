package com.jvond.simubank.infrastructure.events;

import com.jvond.simubank.shared.events.DomainEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
final class DomainEventDispatcher {
    private static final Logger LOG = LoggerFactory.getLogger(DomainEventDispatcher.class);
    private final R2dbcEventOutbox outbox;
    private final EventRegistry registry;
    private final ObjectMapper json;
    private final ApplicationEventPublisher publisher;
    private final OutboxProperties properties;

    DomainEventDispatcher(R2dbcEventOutbox outbox, EventRegistry registry, ObjectMapper json,
                          ApplicationEventPublisher publisher, OutboxProperties properties) {
        this.outbox = outbox;
        this.registry = registry;
        this.json = json;
        this.publisher = publisher;
        this.properties = properties;
    }

    // The scheduler uses a worker thread; listener completion is awaited before acknowledging delivery.
    @Scheduled(fixedDelayString="${banking.events.poll-interval:1s}", initialDelayString="${banking.events.poll-interval:1s}")
    void dispatch() {
        if (!properties.enabled()) return;
        for (int index = 0; index < properties.batchSize(); index++) {
            var event = outbox.claim().block(properties.operationTimeout());
            if (event == null) return;
            try {
                LOG.info("Domain event delivery started eventId={} type={} attempt={}", event.id(), event.type(), event.attempts());
                DomainEvent payload = json.readValue(event.payload(), registry.type(event.type()));
                if (!event.id().equals(payload.eventId())) throw new IllegalStateException("Event identifier mismatch.");
                publisher.publishEvent(payload);
                outbox.delivered(event).block(properties.operationTimeout());
                LOG.info("Domain event delivery completed eventId={} type={}", event.id(), event.type());
            } catch (RuntimeException error) {
                LOG.warn("Domain event delivery failed eventId={} type={} errorType={}",
                        event.id(), event.type(), error.getClass().getSimpleName());
                outbox.failed(event, error.getClass().getSimpleName()).block(properties.operationTimeout());
            }
        }
    }
}
