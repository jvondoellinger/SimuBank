package com.jvond.simubank.apis.accounts.application;

import com.jvond.simubank.shared.payments.PaymentMethod;
import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment.*;
import com.jvond.simubank.apis.accounts.domain.ports.ScheduledPaymentRepository;
import com.jvond.simubank.shared.events.*;
import com.jvond.simubank.shared.identity.AccountIdentityLookup;
import com.jvond.simubank.shared.identity.UserLifecycleLock;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import com.jvond.simubank.shared.jobs.JobQueue;
import org.springframework.stereotype.Service;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public final class ScheduledPaymentService {
    private static final Logger LOG = LoggerFactory.getLogger(ScheduledPaymentService.class);
    private final ScheduledPaymentRepository schedules;
    private final AccountService accounts;
    private final AccountIdentityLookup identities;
    private final DomainEvents events;
    private final TransactionalOperator tx;
    private final UserLifecycleLock lifecycle;
    private final Duration horizon, timeout;
    private final int batch;
    private final JobQueue jobs;

    ScheduledPaymentService(
        ScheduledPaymentRepository schedules,
        AccountService accounts,
        AccountIdentityLookup identities,
        DomainEvents events,
        ReactiveTransactionManager manager,
        UserLifecycleLock lifecycle,
        JobQueue jobs,
        @Value("${banking.schedules.maximum-horizon:365d}") Duration horizon,
        @Value("${banking.schedules.worker.timeout:30s}") Duration timeout,
        @Value("${banking.schedules.worker.batch-size:500}") int batch) {
        this.schedules = schedules;
        this.accounts = accounts;
        this.identities = identities;
        this.events = events;
        this.tx = TransactionalOperator.create(manager);
        this.lifecycle = lifecycle;
        this.horizon = horizon;
        this.timeout = timeout;
        this.batch = batch;
        this.jobs = jobs;
        if (horizon.isNegative() || horizon.isZero() || timeout.isNegative() || timeout.isZero() || batch < 1
            || batch > 500)
            throw new IllegalArgumentException("INVALID_SCHEDULE_CONFIGURATION");
    }

    public Mono<ScheduledPayment> create(
        UUID user,
        UUID id,
        PaymentMethod method,
        UUID destination,
        long amount,
        String description,
        Instant due) {
        return Mono.defer(() -> {
            if (due == null)
                return Mono.error(new IllegalArgumentException("INVALID_SCHEDULE_DATE"));
            ScheduledPayment candidate = new ScheduledPayment(id, user, method, destination, amount, description,
                due.truncatedTo(ChronoUnit.MICROS), Status.SCHEDULED, null, -1);
            return schedules.get(user, id).map(existing -> {
                if (!same(existing, candidate))
                    throw new IllegalArgumentException("SCHEDULE_IDEMPOTENCY_CONFLICT");
                return existing;
            }).switchIfEmpty(Mono.defer(() -> {
                Instant now = Instant.now();
                if (!due.isAfter(now) || due.isAfter(now.plus(horizon)))
                    return Mono.error(new IllegalArgumentException("INVALID_SCHEDULE_DATE"));
                return tx
                    .transactional(lifecycle.acquire(user)
                        .then(identities.find(user)
                            .filter(owner -> owner.active())
                            .switchIfEmpty(Mono.error(new IllegalArgumentException("ACCOUNT_INACTIVE"))))
                        .then(accounts.hasAccount(user))
                        .flatMap(hasAccount -> hasAccount
                            ? schedules.insert(candidate)
                            : Mono.error(new IllegalArgumentException("BANK_ACCOUNT_NOT_FOUND"))))
                    .flatMap(inserted -> inserted
                        ? Mono.just(candidate)
                        : schedules.get(user, id)
                            .filter(existing -> same(existing, candidate))
                            .switchIfEmpty(
                                Mono.error(new IllegalArgumentException("SCHEDULE_IDEMPOTENCY_CONFLICT"))));
            }));
        });
    }

    private boolean same(ScheduledPayment a, ScheduledPayment b) {
        return a.userId().equals(b.userId()) && a.method() == b.method()
            && Objects.equals(a.destinationAccount(), b.destinationAccount()) && a.amount() == b.amount()
            && a.description().equals(b.description()) && a.dueAt().equals(b.dueAt());
    }

    public Mono<ScheduledPayment> get(UUID user, UUID id) {
        return schedules.get(user, id);
    }

    public Mono<List<ScheduledPayment>> list(UUID user, int page, int size) {
        if (page < 0 || size < 1 || size > 100)
            return Mono.error(new IllegalArgumentException("INVALID_SCHEDULE_PAGE"));
        return schedules.list(user, size, (long) page * size).collectList();
    }

    public Mono<Void> cancel(UUID user, UUID id) {
        return schedules.cancel(user, id)
            .flatMap(changed -> changed
                ? Mono.empty()
                : Mono.error(new IllegalArgumentException("SCHEDULE_NOT_CANCELABLE")));
    }

    public Mono<JobQueue.DrainResult> dispatch() {
        return jobs.drain(JobQueue.Kind.SCHEDULED_PAYMENT, batch, schedules::findDue,
            id -> tx.transactional(schedules.claimDue(id)
                .flatMap(p -> events
                    .publish(new ScheduledPaymentDue(UUID.randomUUID(), Instant.now(), p.id(), p.userId(),
                        p.method(), p.destinationAccount(), p.amount(), p.description()))
                    .thenReturn(true))
                .defaultIfEmpty(false)));
    }

    @EventListener
    public void internalTransfer(ScheduledPaymentDue event) {
        if (event.method() != PaymentMethod.INTERNAL_TRANSFER)
            return;
        identities.find(event.userId())
            .filter(owner -> owner.active())
            .flatMap(owner -> accounts
                .transfer(event.userId(), event.destinationAccount(), event.scheduleId(), event.amount())
                .thenReturn(true))
            .defaultIfEmpty(false)
            .flatMap(success -> schedules.complete(event.userId(), event.scheduleId(),
                success ? Status.COMPLETED : Status.FAILED, success ? null : "ACCOUNT_INACTIVE", 0))
            .onErrorResume(IllegalArgumentException.class,
                error -> schedules.complete(event.userId(), event.scheduleId(), Status.FAILED, safeCode(error), 0))
            .block(timeout);
    }

    @EventListener
    public void paymentChanged(PaymentStatusChanged event) {
        Status status = switch (event.status()) {
            case PENDING -> Status.DISPATCHED;
            case REQUIRES_ACTION -> Status.WAITING_ACTION;
            case PROCESSING -> Status.PROCESSING;
            case SUCCEEDED, REFUNDED, PARTIALLY_REFUNDED, REFUND_PENDING -> Status.COMPLETED;
            case FAILED, CANCELED -> Status.FAILED;
            case DISPUTED, REVIEW_REQUIRED -> Status.REVIEW_REQUIRED;
        };
        schedules.complete(event.userId(), event.paymentId(), status, null, event.version()).block(timeout);
    }

    @EventListener
    public void rejected(ScheduledPaymentRejected event) {
        schedules.complete(event.userId(), event.scheduleId(), Status.FAILED, event.reason(), 0).block(timeout);
    }

    @EventListener
    public void deleted(UserDeleted event) {
        schedules.deleteByUser(event.userId()).block(timeout);
    }

    @Bean
    static EventType scheduledPaymentDueType() {
        return new EventType("account.scheduled-payment-due.v1", ScheduledPaymentDue.class);
    }

    private String safeCode(IllegalArgumentException error) {
        String code = error.getMessage();
        return code != null && code.matches("[A-Z_]+") ? code : "SCHEDULE_EXECUTION_REJECTED";
    }
}
