package com.jvond.simubank.shared.identity;

import reactor.core.publisher.Mono;
import java.util.UUID;

public interface CurrentActor {
    Mono<Actor> current();

    record Actor(UUID userId, boolean administrator) {
    }
}
