package com.jvond.simubank.apis.statements.domain.ports;

import com.jvond.simubank.apis.statements.domain.StatementEntry;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.util.UUID;

public interface StatementRepository {
    Mono<Void> project(StatementEntry entry);
    Flux<StatementEntry> find(UUID userId,int limit,long offset);
    Mono<Long> count(UUID userId);
    Mono<Void> remove(UUID userId);
    Flux<Transition> history(UUID userId,UUID reference);
    record Transition(String category,long version,String status,long refundedAmount,java.time.Instant occurredAt){}
}
