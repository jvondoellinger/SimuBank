package com.jvond.simubank.apis.clients.adapters.persistence.r2dbc;

import com.jvond.simubank.apis.clients.domain.ports.ClientChangeRepository;
import com.jvond.simubank.apis.clients.domain.valueobjects.ClientChange;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

@Component
final class R2dbcClientChangeAdapter implements ClientChangeRepository {
    private final R2dbcClientChangeRepository data;
    private final ObjectMapper json;

    R2dbcClientChangeAdapter(R2dbcClientChangeRepository data, ObjectMapper json) {
        this.data = data;
        this.json = json;
    }

    @Override
    public Mono<Boolean> acquireRequest(UUID clientId, Instant now, Duration window, int maxRequests,
            Duration minimumInterval) {
        return data.acquire(clientId, now, now.minus(window), maxRequests, now.minus(minimumInterval)).hasElement();
    }

    @Override
    public Mono<Void> replace(Pending pending) {
        return data.replace(pending.requestId(), pending.clientId(), pending.userId(), pending.contactVersion(),
                json.writeValueAsString(pending.proposed()), pending.createdAt(), pending.expiresAt());
    }

    @Override
    public Mono<Pending> lock(UUID userId, UUID requestId) {
        return data.lock(requestId, userId)
                .map(row -> new Pending(row.requestId(), row.clientId(), row.userId(), row.contactVersion(),
                        json.readValue(row.proposal(), ClientChange.class), row.createdAt(), row.expiresAt(),
                        row.attempts()));
    }

    @Override
    public Mono<Boolean> isPending(UUID userId, UUID requestId, Instant now) {
        return data.existsByRequestIdAndUserIdAndExpiresAtAfter(requestId, userId, now);
    }

    @Override
    public Mono<Void> failedAttempt(UUID requestId) {
        return data.failedAttempt(requestId);
    }

    @Override
    public Mono<Void> remove(UUID requestId) {
        return data.deleteById(requestId);
    }

    @Override
    public Mono<Void> removeExpired(Instant now) {
        return data.deleteByExpiresAtLessThanEqual(now);
    }
}
