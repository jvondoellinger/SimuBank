package com.jvond.simubank.infrastructure.identity.r2dbc;

import com.jvond.simubank.shared.identity.UserLifecycleLock;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.reactive.TransactionSynchronizationManager;
import reactor.core.publisher.Mono;

@Component
final class R2dbcUserLifecycleLock implements UserLifecycleLock {
    private final R2dbcUserLifecycleRepository data;

    R2dbcUserLifecycleLock(R2dbcUserLifecycleRepository data) {
        this.data = data;
    }

    @Override
    public Mono<Void> acquire(UUID userId) {
        long key = userId.getMostSignificantBits() ^ userId.getLeastSignificantBits();
        return TransactionSynchronizationManager.forCurrentTransaction()
                .flatMap(tx -> {
                    if (!tx.isActualTransactionActive())
                        return Mono.error(new IllegalStateException("USER_LIFECYCLE_LOCK_REQUIRES_TRANSACTION"));
                    return data.lock(key);
                });
    }
}
