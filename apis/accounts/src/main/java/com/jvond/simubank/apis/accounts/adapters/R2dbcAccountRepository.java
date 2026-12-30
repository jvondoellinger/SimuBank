package com.jvond.simubank.apis.accounts.adapters;

import com.jvond.simubank.apis.accounts.domain.aggregates.BankAccount;
import com.jvond.simubank.apis.accounts.domain.ports.AccountRepository;
import com.jvond.simubank.shared.accounts.AccountLedger.Operation;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.List;
import java.util.UUID;
import io.r2dbc.spi.Row;

@Component
final class R2dbcAccountRepository implements AccountRepository {
    private final DatabaseClient db;
    R2dbcAccountRepository(DatabaseClient db){this.db=db;}
    @Override public Mono<Void> create(UUID userId,UUID clientId){
        return db.sql("INSERT INTO simubank.bank_accounts(id,user_id,client_id) VALUES(:id,:user,:client) ON CONFLICT(user_id) DO NOTHING")
                .bind("id",UUID.randomUUID()).bind("user",userId).bind("client",clientId).fetch().rowsUpdated().then();
    }
    @Override public Mono<UUID> ownerOf(UUID accountId) {
        return db.sql("SELECT user_id FROM simubank.bank_accounts WHERE id=:id")
                .bind("id", accountId).map((row, metadata) -> row.get("user_id", UUID.class)).one();
    }
    @Override public Mono<BankAccount> findByUser(UUID userId){
        return db.sql("SELECT * FROM simubank.bank_accounts WHERE user_id=:user").bind("user",userId).map((r,m)->account(r)).one();
    }
    @Override public Mono<BankAccount> lockByUser(UUID userId){
        return db.sql("SELECT * FROM simubank.bank_accounts WHERE user_id=:user FOR UPDATE").bind("user",userId).map((r,m)->account(r)).one();
    }
    @Override public Mono<List<BankAccount>> lockTransfer(UUID userId,UUID destination){
        return db.sql("SELECT * FROM simubank.bank_accounts WHERE user_id=:user OR id=:destination ORDER BY id FOR UPDATE")
                .bind("user",userId).bind("destination",destination).map((r,m)->account(r)).all().collectList();
    }
    @Override public Mono<Long> entryAmount(UUID accountId,UUID reference,Operation operation){
        return db.sql("SELECT amount FROM simubank.account_entries WHERE account_id=:account AND reference_id=:reference AND operation=:operation")
                .bind("account",accountId).bind("reference",reference).bind("operation",operation.name()).map((r,m)->r.get("amount",Long.class)).one();
    }
    @Override public Mono<Void> writeEntry(BankAccount before,BankAccount after,UUID reference,Operation operation,long amount){
        return db.sql("UPDATE simubank.bank_accounts SET balance=:balance,reserved=:reserved WHERE id=:id")
                .bind("balance",after.balance()).bind("reserved",after.reserved()).bind("id",after.id()).fetch().rowsUpdated()
                .flatMap(count->count==1?db.sql("""
                        INSERT INTO simubank.account_entries(account_id,reference_id,operation,amount,balance_delta,reserved_delta)
                        VALUES(:account,:reference,:operation,:amount,:balance,:reserved)
                        """).bind("account",after.id()).bind("reference",reference).bind("operation",operation.name()).bind("amount",amount)
                        .bind("balance",Math.subtractExact(after.balance(),before.balance())).bind("reserved",Math.subtractExact(after.reserved(),before.reserved()))
                        .fetch().rowsUpdated():Mono.error(new IllegalStateException("ACCOUNT_NOT_FOUND"))).then();
    }
    @Override public Mono<Transfer> findTransfer(UUID reference){
        return db.sql("SELECT * FROM simubank.account_transfers WHERE id=:id").bind("id",reference)
                .map((r,m)->new Transfer(reference,r.get("source_account",UUID.class),r.get("destination_account",UUID.class),r.get("amount",Long.class))).one();
    }
    @Override public Mono<Void> recordTransfer(Transfer transfer){
        return db.sql("INSERT INTO simubank.account_transfers(id,source_account,destination_account,amount) VALUES(:id,:source,:destination,:amount)")
                .bind("id",transfer.id()).bind("source",transfer.sourceAccount()).bind("destination",transfer.destinationAccount()).bind("amount",transfer.amount()).fetch().rowsUpdated().then();
    }
    @Override public Mono<Void> remove(UUID userId){
        return db.sql("DELETE FROM simubank.bank_accounts WHERE user_id=:user").bind("user",userId).fetch().rowsUpdated()
                .then(db.sql("DELETE FROM simubank.account_transfers WHERE source_account IS NULL AND destination_account IS NULL").fetch().rowsUpdated()).then();
    }
    private BankAccount account(Row r){return new BankAccount(r.get("id",UUID.class),r.get("user_id",UUID.class),r.get("balance",Long.class),r.get("reserved",Long.class));}
}
