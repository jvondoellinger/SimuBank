package com.jvond.simubank.apis.accounts.adapters;

import com.jvond.simubank.apis.accounts.domain.aggregates.BankAccount;
import com.jvond.simubank.apis.accounts.domain.ports.AccountRepository;
import com.jvond.simubank.shared.accounts.AccountLedger.Operation;
import java.util.List;
import java.util.UUID;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
final class R2dbcAccountRepository implements AccountRepository {
    private final AccountDataRepository data;
    private final TransferDataRepository transfers;
    private final R2dbcEntityTemplate template;

    R2dbcAccountRepository(
        AccountDataRepository data,
        TransferDataRepository transfers,
        R2dbcEntityTemplate template) {
        this.template = template;
        this.data = data;
        this.transfers = transfers;
    }

    @Override
    public Mono<Void> create(UUID userId, UUID clientId) {
        return data.open(UUID.randomUUID(), userId, clientId);
    }

    @Override
    public Mono<BankAccount> findByUser(UUID userId) {
        return data.findByUserId(userId).map(AccountRow::toDomain);
    }

    @Override
    public Mono<BankAccount> lockByUser(UUID userId) {
        return data.lockByUser(userId).map(AccountRow::toDomain);
    }

    @Override
    public Mono<List<BankAccount>> lockTransfer(UUID userId, UUID destination) {
        return data.lockTransfer(userId, destination).map(AccountRow::toDomain).collectList();
    }

    @Override
    public Mono<Long> entryAmount(UUID accountId, UUID reference, Operation operation) {
        return data.entryAmount(accountId, reference, operation.name());
    }

    @Override
    public Mono<Void> writeEntry(
        BankAccount before,
        BankAccount after,
        UUID reference,
        Operation operation,
        long amount) {
        return data.updateBalance(after.id(), after.balance(), after.reserved()).flatMap(count -> {
            if (count != 1)
                return Mono.error(new IllegalStateException("ACCOUNT_NOT_FOUND"));
            return data.appendEntry(after.id(), reference, operation.name(), amount,
                Math.subtractExact(after.balance(), before.balance()),
                Math.subtractExact(after.reserved(), before.reserved()));
        });
    }

    @Override
    public Mono<Transfer> findTransfer(UUID reference) {
        return transfers.findById(reference).map(TransferRow::toDomain);
    }

    @Override
    public Mono<Void> recordTransfer(Transfer transfer) {
        return template.insert(new TransferRow(transfer.id(), transfer.sourceAccount(),
            transfer.destinationAccount(), transfer.amount())).then();
    }

    @Override
    public Mono<Void> remove(UUID userId) {
        return data.deleteByUserId(userId)
            .then(transfers.deleteBySourceAccountIsNullAndDestinationAccountIsNull());
    }
}
