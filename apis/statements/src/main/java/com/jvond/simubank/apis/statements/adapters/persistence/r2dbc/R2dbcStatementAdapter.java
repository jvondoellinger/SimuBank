package com.jvond.simubank.apis.statements.adapters.persistence.r2dbc;

import com.jvond.simubank.shared.payments.ActualPaymentMethod;

import com.jvond.simubank.apis.statements.domain.StatementEntry;
import com.jvond.simubank.apis.statements.domain.ports.StatementRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
final class R2dbcStatementAdapter implements StatementRepository {
    private final R2dbcStatementRepository data;

    R2dbcStatementAdapter(R2dbcStatementRepository data) {
        this.data = data;
    }

    @Override
    public Mono<Void> project(StatementEntry entry) {
        return data.project(entry.userId(), entry.referenceId(), entry.category().name(), entry.method().name(), ActualPaymentMethod.codeOf(entry.actualMethod()),
                        entry.direction().name(), entry.amount(), entry.refundedAmount(), entry.status().name(), entry.description(),
                        entry.version(), entry.createdAt(), entry.updatedAt())
                .then(data.appendHistory(entry.userId(), entry.referenceId(), entry.category().name(), entry.version(),
                        entry.status().name(), entry.refundedAmount(), entry.updatedAt()));
    }

    @Override
    public Flux<StatementEntry> find(UUID userId, int limit, long offset) {
        return data.page(userId, limit, offset).map(StatementRow::toDomain);
    }

    @Override
    public Mono<Long> count(UUID userId) {
        return data.countByUserId(userId);
    }

    @Override
    public Flux<Transition> history(UUID userId, UUID reference) {
        return data.history(userId, reference);
    }

    @Override
    public Mono<Void> remove(UUID userId) {
        return data.deleteByUserId(userId);
    }
}
