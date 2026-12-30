package com.jvond.simubank.infrastructure.events;

import com.jvond.simubank.shared.events.DomainEvent;
import com.jvond.simubank.shared.events.EventType;
import org.springframework.stereotype.Component;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
final class EventRegistry {
    private final Map<String, Class<? extends DomainEvent>> byName;
    private final Map<Class<? extends DomainEvent>, String> byClass;

    EventRegistry(List<EventType> registrations) {
        Map<String, Class<? extends DomainEvent>> names = new HashMap<>();
        Map<Class<? extends DomainEvent>, String> classes = new HashMap<>();
        for (EventType type : registrations) {
            if (names.putIfAbsent(type.name(), type.payloadType()) != null
                || classes.putIfAbsent(type.payloadType(), type.name()) != null) {
                throw new IllegalStateException("Duplicate domain event registration.");
            }
        }
        byName = Map.copyOf(names);
        byClass = Map.copyOf(classes);
    }

    String name(DomainEvent event) {
        String name = byClass.get(event.getClass());
        if (name == null)
            throw new IllegalArgumentException("Unregistered domain event.");
        return name;
    }

    Class<? extends DomainEvent> type(String name) {
        Class<? extends DomainEvent> type = byName.get(name);
        if (type == null)
            throw new IllegalArgumentException("Unrecognized domain event.");
        return type;
    }
}
