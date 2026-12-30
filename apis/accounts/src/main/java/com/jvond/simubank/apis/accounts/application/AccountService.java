package com.jvond.simubank.apis.accounts.application;

import com.jvond.simubank.apis.accounts.domain.aggregates.BankAccount;
import com.jvond.simubank.apis.accounts.domain.ports.AccountRepository;
import com.jvond.simubank.shared.accounts.AccountLedger;
import com.jvond.simubank.shared.events.*;
import com.jvond.simubank.shared.identity.AccountIdentityLookup;
import com.jvond.simubank.shared.identity.UserLifecycleLock;
import com.jvond.simubank.shared.money.Money;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import java.time.*;
import java.util.UUID;

@Service
public final class AccountService implements AccountLedger {
    private static final Logger LOG = LoggerFactory.getLogger(AccountService.class);
    private final AccountRepository accounts;
    private final AccountIdentityLookup identities;
    private final DomainEvents events;
    private final TransactionalOperator tx;
    private final UserLifecycleLock lifecycle;

    AccountService(
        AccountRepository accounts,
        AccountIdentityLookup identities,
        DomainEvents events,
        ReactiveTransactionManager manager,
        UserLifecycleLock lifecycle) {
        this.accounts = accounts;
        this.identities = identities;
        this.events = events;
        this.tx = TransactionalOperator.create(manager);
        this.lifecycle = lifecycle;
    }

    public Mono<BankAccount> get(UUID userId) {
        return accounts.findByUser(userId);
    }

    @Override
    public Mono<Boolean> hasAccount(UUID userId) {
        return accounts.findByUser(userId).hasElement();
    }

    @Override
    public Mono<Void> apply(UUID userId, UUID reference, Operation operation, Money amount) {
        return tx.transactional(accounts.lockByUser(userId)
            .switchIfEmpty(Mono.error(new IllegalArgumentException("BANK_ACCOUNT_NOT_FOUND")))
            .flatMap(account -> post(account, reference, operation, amount)));
    }

    private Mono<Void> post(BankAccount account, UUID reference, Operation operation, Money amount) {
        return accounts.entryAmount(account.id(), reference, operation).map(previous -> {
            if (previous != amount.minorUnits())
                throw new IllegalArgumentException("LEDGER_IDEMPOTENCY_CONFLICT");
            return true;
        }).defaultIfEmpty(false).flatMap(recorded -> {
            if (recorded)
                return Mono.empty();
            return verifyReservation(account, reference, operation, amount)
                .then(Mono.defer(() -> accounts.writeEntry(account, account.apply(operation, amount), reference,
                    operation, amount.minorUnits())))
                .doOnSuccess(ignored -> LOG.info("Ledger operation recorded reference={} operation={}", reference,
                    operation));
        });
    }

    private Mono<Void> verifyReservation(BankAccount account, UUID reference, Operation operation, Money amount) {
        if (operation != Operation.CAPTURE && operation != Operation.RELEASE)
            return Mono.empty();
        Operation opposite = operation == Operation.CAPTURE ? Operation.RELEASE : Operation.CAPTURE;
        return accounts.entryAmount(account.id(), reference, Operation.RESERVE)
            .filter(value -> value == amount.minorUnits())
            .switchIfEmpty(Mono.error(new IllegalArgumentException("RESERVATION_NOT_FOUND")))
            .then(accounts.entryAmount(account.id(), reference, opposite).hasElement())
            .flatMap(alreadyResolved -> alreadyResolved
                ? Mono.error(new IllegalArgumentException("RESERVATION_ALREADY_RESOLVED"))
                : Mono.empty());
    }

    public Mono<UUID> transfer(UUID userId, UUID destination, UUID reference, long minorUnits) {
        if (reference == null || destination == null)
            return Mono.error(new IllegalArgumentException("INVALID_TRANSFER"));
        Money amount = Money.brl(minorUnits).requirePositive();
        return tx.transactional(accounts.lockTransfer(userId, destination).flatMap(locked -> {
            var source = locked.stream()
                .filter(a -> a.userId().equals(userId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("BANK_ACCOUNT_NOT_FOUND"));
            var receiver = locked.stream()
                .filter(a -> a.id().equals(destination))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("DESTINATION_NOT_FOUND"));
            if (source.id().equals(receiver.id()))
                return Mono.error(new IllegalArgumentException("SAME_ACCOUNT_TRANSFER"));
            return accounts.findTransfer(reference).map(existing -> {
                if (!source.id().equals(existing.sourceAccount())
                    || !receiver.id().equals(existing.destinationAccount()) || existing.amount() != minorUnits)
                    throw new IllegalArgumentException("TRANSFER_IDEMPOTENCY_CONFLICT");
                return true;
            }).defaultIfEmpty(false).flatMap(recorded -> {
                if (recorded)
                    return Mono.just(reference);
                return post(source, reference, Operation.TRANSFER_DEBIT, amount)
                    .then(Mono.defer(() -> post(receiver, reference, Operation.TRANSFER_CREDIT, amount)))
                    .then(accounts.recordTransfer(
                        new AccountRepository.Transfer(reference, source.id(), receiver.id(), minorUnits)))
                    .then(events.publish(new TransferCompleted(UUID.randomUUID(), Instant.now(), reference, userId,
                        receiver.userId(), minorUnits)))
                    .thenReturn(reference);
            });
        }));
    }

    @EventListener
    public void createAccount(ClientCreated event) {
        tx.transactional(lifecycle.acquire(event.userId())
            .then(identities.find(event.userId()))
            .flatMap(ignored -> accounts.create(event.userId(), event.clientId()))).block(Duration.ofSeconds(30));
    }

    @EventListener
    public void deleteAccount(UserDeleted event) {
        tx.transactional(accounts.remove(event.userId())).block(Duration.ofSeconds(30));
    }

    @Bean
    static EventType transferCompletedEventType() {
        return new EventType("account.transfer-completed.v1", TransferCompleted.class);
    }
}
