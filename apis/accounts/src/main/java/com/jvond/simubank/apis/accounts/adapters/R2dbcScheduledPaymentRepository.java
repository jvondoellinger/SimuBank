package com.jvond.simubank.apis.accounts.adapters;

import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import com.jvond.simubank.apis.accounts.domain.ports.ScheduledPaymentRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
final class R2dbcScheduledPaymentRepository implements ScheduledPaymentRepository {
    private final ScheduleDataRepository data;

    R2dbcScheduledPaymentRepository(ScheduleDataRepository data) {
        this.data = data;
    }

    @Override
    public Mono<Boolean> insert(ScheduledPayment payment) {
        return data
            .schedule(payment.id(), payment.userId(), payment.method().name(), payment.destinationAccount(),
                payment.amount(), payment.description(), payment.dueAt(), payment.status().name())
            .map(count -> count == 1);
    }

    @Override
    public Mono<ScheduledPayment> get(UUID userId, UUID id) {
        return data.findByUserIdAndId(userId, id).map(ScheduleRow::toDomain);
    }

    @Override
    public Flux<ScheduledPayment> list(UUID userId, int limit, long offset) {
        return data.page(userId, limit, offset).map(ScheduleRow::toDomain);
    }

    @Override
    public Flux<UUID> findDue(int limit) {
        return data.findDue(limit);
    }

    @Override
    public Mono<ScheduledPayment> claimDue(UUID id) {
        return data.claimDue(id).map(ScheduleRow::toDomain);
    }

    @Override
    public Mono<Boolean> cancel(UUID userId, UUID id) {
        return data.cancel(userId, id).map(count -> count == 1);
    }

    @Override
    public Mono<Void> complete(
        UUID userId,
        UUID id,
        ScheduledPayment.Status status,
        String failureCode,
        long version) {
        return data.complete(userId, id, status.name(), failureCode, version);
    }

    @Override
    public Mono<Void> deleteByUser(UUID userId) {
        return data.deleteRelated(userId);
    }
}
