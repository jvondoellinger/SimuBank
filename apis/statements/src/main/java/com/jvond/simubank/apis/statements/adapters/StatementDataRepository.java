package com.jvond.simubank.apis.statements.adapters;

import com.jvond.simubank.apis.statements.domain.ports.StatementRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

interface StatementDataRepository extends Repository<StatementRow, UUID> {

    Mono<Long> countByUserId(UUID userId);

    Mono<Void> deleteByUserId(UUID userId);

    @Modifying
    @Query("""
            INSERT INTO simubank.statement_entries(user_id,reference_id,category,method,actual_method,direction,amount,refunded_amount,status,description,version,created_at,updated_at)
            VALUES(:user,:id,:category,:method,:actual,:direction,:amount,:refunded,:status,:description,:version,:created,:updated)
            ON CONFLICT(user_id,reference_id,category) DO UPDATE SET actual_method=EXCLUDED.actual_method,status=EXCLUDED.status,
            refunded_amount=EXCLUDED.refunded_amount,version=EXCLUDED.version,updated_at=EXCLUDED.updated_at
            WHERE statement_entries.version<EXCLUDED.version
            """)
    Mono<Void> project(
        UUID user,
        UUID id,
        String category,
        String method,
        String actual,
        String direction,
        long amount,
        long refunded,
        String status,
        String description,
        long version,
        Instant created,
        Instant updated);

    @Modifying
    @Query("""
            INSERT INTO simubank.statement_status_history(user_id,reference_id,category,version,status,refunded_amount,occurred_at)
            VALUES(:user,:reference,:category,:version,:status,:refunded,:occurred) ON CONFLICT DO NOTHING
            """)
    Mono<Void> appendHistory(
        UUID user,
        UUID reference,
        String category,
        long version,
        String status,
        long refunded,
        Instant occurred);

    @Query("""
            SELECT * FROM simubank.statement_entries WHERE user_id=:user ORDER BY created_at DESC,reference_id,category
            LIMIT :limit OFFSET :offset
            """)
    Flux<StatementRow> page(UUID user, int limit, long offset);

    @Query("""
            SELECT * FROM simubank.statement_status_history WHERE user_id=:user AND reference_id=:reference
            ORDER BY category,version
            """)
    Flux<StatementRepository.Transition> history(UUID user, UUID reference);
}
