package com.jvond.simubank.shared.events;

import java.util.Objects;

/** Explicit, versioned wire identity for a shared event contract. */
public record EventType(String name, Class<? extends DomainEvent> payloadType) {
    public EventType {
        Objects.requireNonNull(name);
        Objects.requireNonNull(payloadType);
        if (!name.matches("[a-z][a-z0-9.-]{1,100}\\.v[1-9][0-9]*")) {
            throw new IllegalArgumentException("A versioned event name is required.");
        }
    }
}
