package com.jvond.simubank.apis.clients.domain.ports;

import com.jvond.simubank.apis.clients.domain.valueobjects.ClientChange;
import reactor.core.publisher.Mono;
import java.time.*;
import java.util.UUID;

public interface ClientChangeRepository {
    Mono<Boolean> acquireRequest(
        UUID clientId,
        Instant now,
        Duration window,
        int maxRequests,
        Duration minimumInterval);

    Mono<Void> replace(Pending pending);

    Mono<Pending> lock(UUID userId, UUID requestId);

    Mono<Boolean> isPending(UUID userId, UUID requestId, Instant now);

    Mono<Void> failedAttempt(UUID requestId);

    Mono<Void> remove(UUID requestId);

    Mono<Void> removeExpired(Instant now);

    record Pending(
        UUID requestId,
        UUID clientId,
        UUID userId,
        long contactVersion,
        ClientChange proposed,
        Instant createdAt,
        Instant expiresAt,
        int attempts) {
    }
}
