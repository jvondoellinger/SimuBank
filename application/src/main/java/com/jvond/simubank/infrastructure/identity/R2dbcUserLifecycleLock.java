package com.jvond.simubank.infrastructure.identity;

import com.jvond.simubank.shared.identity.UserLifecycleLock;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.reactive.TransactionSynchronizationManager;
import reactor.core.publisher.Mono;
import java.util.UUID;

@Component
final class R2dbcUserLifecycleLock implements UserLifecycleLock {
    private final DatabaseClient database;
    R2dbcUserLifecycleLock(DatabaseClient database){this.database=database;}
    @Override public Mono<Void> acquire(UUID userId){
        long key=userId.getMostSignificantBits()^userId.getLeastSignificantBits();
        return TransactionSynchronizationManager.forCurrentTransaction().flatMap(tx->{
            if(!tx.isActualTransactionActive())return Mono.error(new IllegalStateException("USER_LIFECYCLE_LOCK_REQUIRES_TRANSACTION"));
            return database.sql("SELECT pg_advisory_xact_lock(:key)").bind("key",key).map((r,m)->true).one().then();
        });
    }
}
