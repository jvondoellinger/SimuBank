package com.jvond.simubank.infrastructure.identity;

import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
final class LifecycleDataRepository {
    private final DatabaseClient database;

    LifecycleDataRepository(DatabaseClient database) {
        this.database = database;
    }

    Mono<Void> lock(long key) {
        return database.sql("SELECT pg_advisory_xact_lock(:key)")
                .bind("key", key)
                .map((row, metadata) -> true)
                .one()
                .then();
    }
}
