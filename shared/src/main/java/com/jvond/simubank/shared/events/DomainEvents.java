package com.jvond.simubank.shared.events;

import reactor.core.publisher.Mono;

/** Persists an event in the current business transaction for asynchronous delivery. */
public interface DomainEvents {
    Mono<Void> publish(DomainEvent event);
}
