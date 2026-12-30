package com.jvond.simubank.apis.accounts.adapters;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

interface ScheduleDataRepository extends R2dbcRepository<ScheduleRow, UUID> {

    Mono<ScheduleRow> findByUserIdAndId(UUID userId, UUID id);

    @Modifying
    @Query("""
            INSERT INTO simubank.scheduled_payments(id,user_id,method,destination_account,amount,description,due_at,status)
            VALUES(:id,:user,:method,:destination,:amount,:description,:due,:status) ON CONFLICT(id) DO NOTHING
            """)
    Mono<Integer> schedule(
        UUID id,
        UUID user,
        String method,
        UUID destination,
        long amount,
        String description,
        Instant due,
        String status);

    @Query("""
            SELECT * FROM simubank.scheduled_payments WHERE user_id=:user ORDER BY created_at DESC,id
            LIMIT :limit OFFSET :offset
            """)
    Flux<ScheduleRow> page(UUID user, int limit, long offset);

    @Query("""
            SELECT id FROM simubank.scheduled_payments WHERE status='SCHEDULED' AND due_at<=now()
            ORDER BY due_at,id LIMIT :limit
            """)
    Flux<UUID> findDue(int limit);

    @Query("""
            WITH candidate AS (SELECT id FROM simubank.scheduled_payments WHERE id=:id AND status='SCHEDULED'
            AND due_at<=now() FOR UPDATE SKIP LOCKED)
            UPDATE simubank.scheduled_payments p SET status='DISPATCHED',updated_at=now()
            FROM candidate c WHERE p.id=c.id RETURNING p.*
            """)
    Mono<ScheduleRow> claimDue(UUID id);

    @Modifying
    @Query("""
            UPDATE simubank.scheduled_payments SET status='CANCELED',updated_at=now() WHERE user_id=:user
            AND id=:id AND status='SCHEDULED'
            """)
    Mono<Integer> cancel(UUID user, UUID id);

    @Modifying
    @Query("""
            UPDATE simubank.scheduled_payments SET status=:status,failure_code=:failure,payment_version=:version,updated_at=now()
            WHERE user_id=:user AND id=:id AND status NOT IN ('CANCELED','SCHEDULED','COMPLETED','FAILED')
            AND payment_version<:version
            """)
    Mono<Void> complete(UUID user, UUID id, String status, String failure, long version);

    @Modifying
    @Query("""
            DELETE FROM simubank.scheduled_payments WHERE user_id=:user OR destination_account IN (SELECT id
            FROM simubank.bank_accounts WHERE user_id=:user)
            """)
    Mono<Void> deleteRelated(UUID user);
}
