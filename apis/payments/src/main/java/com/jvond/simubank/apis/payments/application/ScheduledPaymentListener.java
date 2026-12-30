package com.jvond.simubank.apis.payments.application;

import com.jvond.simubank.shared.payments.PaymentMethod;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.events.*;
import com.jvond.simubank.shared.identity.AccountIdentityLookup;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import java.time.*;
import java.util.UUID;

@Component
final class ScheduledPaymentListener {
    private final PaymentService payments;
    private final AccountIdentityLookup identities;
    private final DomainEvents events;
    private final TransactionalOperator tx;

    ScheduledPaymentListener(
        PaymentService payments,
        AccountIdentityLookup identities,
        DomainEvents events,
        ReactiveTransactionManager manager) {
        this.payments = payments;
        this.identities = identities;
        this.events = events;
        this.tx = TransactionalOperator.create(manager);
    }

    @EventListener
    public void execute(ScheduledPaymentDue event) {
        if (event.method() == PaymentMethod.INTERNAL_TRANSFER)
            return;
        identities.find(event.userId())
            .filter(owner -> owner.active())
            .flatMap(owner -> payments.create(event.userId(), event.scheduleId(),
                Payment.Method.valueOf(event.method().name()), Payment.Direction.PURCHASE, event.amount(),
                event.description()))
            .switchIfEmpty(reject(event, "ACCOUNT_INACTIVE").then(Mono.empty()))
            .onErrorResume(IllegalArgumentException.class,
                error -> reject(event, safeCode(error)).then(Mono.empty()))
            .block(Duration.ofSeconds(30));
    }

    private Mono<Void> reject(ScheduledPaymentDue event, String reason) {
        return tx.transactional(events.publish(new ScheduledPaymentRejected(UUID.randomUUID(), Instant.now(),
            event.scheduleId(), event.userId(), reason)));
    }

    private String safeCode(IllegalArgumentException e) {
        String code = e.getMessage();
        return code != null && code.matches("[A-Z_]+") ? code : "SCHEDULE_EXECUTION_REJECTED";
    }

    @Bean
    static EventType scheduledPaymentRejectedType() {
        return new EventType("payment.scheduled-payment-rejected.v1", ScheduledPaymentRejected.class);
    }
}
