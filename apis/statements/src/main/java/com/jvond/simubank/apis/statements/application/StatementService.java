package com.jvond.simubank.apis.statements.application;

import com.jvond.simubank.apis.statements.domain.StatementEntry.Category;
import com.jvond.simubank.shared.payments.PaymentDirection;
import com.jvond.simubank.shared.payments.PaymentStatus;
import com.jvond.simubank.shared.payments.PaymentMethod;
import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import com.jvond.simubank.apis.statements.domain.StatementEntry;
import com.jvond.simubank.apis.statements.domain.ports.StatementRepository;
import com.jvond.simubank.shared.events.*;
import com.jvond.simubank.shared.identity.AccountIdentityLookup;
import com.jvond.simubank.shared.identity.UserLifecycleLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import java.time.Duration;
import java.util.*;

@Service
public final class StatementService {
    private final StatementRepository entries;
    private final AccountIdentityLookup identities;
    private final TransactionalOperator tx;
    private final UserLifecycleLock lifecycle;
    private final int maxPage;

    StatementService(
        StatementRepository entries,
        AccountIdentityLookup identities,
        ReactiveTransactionManager manager,
        UserLifecycleLock lifecycle,
        @Value("${banking.statements.maximum-page-size:100}") int maxPage) {
        this.entries = entries;
        this.identities = identities;
        this.tx = TransactionalOperator.create(manager);
        this.maxPage = maxPage;
        this.lifecycle = lifecycle;
    }

    public Mono<Page> list(UUID userId, int page, int size) {
        if (page < 0 || size < 1 || size > maxPage)
            return Mono.error(new IllegalArgumentException("INVALID_STATEMENT_PAGE"));
        return tx.transactional(entries.find(userId, size, (long) page * size)
            .collectList()
            .flatMap(items -> entries.count(userId).map(total -> new Page(items, page, size, total))));
    }

    public Mono<List<StatementRepository.Transition>> history(UUID userId, UUID reference) {
        return entries.history(userId, reference).collectList();
    }

    @EventListener
    public void paymentChanged(PaymentStatusChanged event) {
        StatementEntry entry = new StatementEntry(event.userId(), event.paymentId(), Category.PAYMENT,
            event.method(), ActualPaymentMethod.fromNullable(event.actualMethod()), event.direction(),
            event.amount(), event.refundedAmount(), event.status(), event.description(), event.version(),
            event.createdAt(), event.occurredAt());
        tx.transactional(projectIfOwnerExists(entry)).block(Duration.ofSeconds(30));
    }

    @EventListener
    public void transferCompleted(TransferCompleted event) {
        StatementEntry debit = transferEntry(event, event.sourceUserId(), PaymentDirection.OUT);
        StatementEntry credit = transferEntry(event, event.destinationUserId(), PaymentDirection.IN);
        tx.transactional(projectIfOwnerExists(debit))
            .then(Mono.defer(() -> tx.transactional(projectIfOwnerExists(credit))))
            .block(Duration.ofSeconds(30));
    }

    private StatementEntry transferEntry(TransferCompleted event, UUID userId, PaymentDirection direction) {
        return new StatementEntry(userId, event.transferId(), Category.TRANSFER, PaymentMethod.INTERNAL_TRANSFER,
            ActualPaymentMethod.of(PaymentMethod.INTERNAL_TRANSFER), direction, event.amount(), 0,
            PaymentStatus.SUCCEEDED, "Internal transfer", 0, event.occurredAt(), event.occurredAt());
    }

    @EventListener
    public void deleteUser(UserDeleted event) {
        tx.transactional(entries.remove(event.userId())).block(Duration.ofSeconds(30));
    }

    private Mono<Void> projectIfOwnerExists(StatementEntry entry) {
        return entry.userId() == null
            ? Mono.empty()
            : lifecycle.acquire(entry.userId())
                .then(identities.find(entry.userId()))
                .flatMap(owner -> entries.project(entry));
    }

    public record Page(List<StatementEntry> items, int page, int size, long total) {
    }
}
