package com.jvond.simubank.apis.accounts.domain.ports;

import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.util.UUID;

public interface ScheduledPaymentRepository {
    Mono<Boolean> insert(ScheduledPayment payment);

    Mono<ScheduledPayment> get(UUID userId, UUID id);

    Flux<ScheduledPayment> list(UUID userId, int limit, long offset);

    Flux<UUID> findDue(int limit);

    Mono<ScheduledPayment> claimDue(UUID id);

    Mono<Boolean> cancel(UUID userId, UUID id);

    Mono<Void> complete(UUID userId, UUID id, ScheduledPayment.Status status, String failureCode, long version);

    Mono<Void> deleteByUser(UUID userId);
}
