package com.jvond.simubank.shared.identity;

import reactor.core.publisher.Mono;
import java.util.UUID;

/** Serializes writes that depend on the continued existence of a user with permanent erasure. */
public interface UserLifecycleLock {
    Mono<Void> acquire(UUID userId);
}
