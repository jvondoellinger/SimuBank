package com.jvond.simubank.infrastructure.events.r2dbc;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.Repository;
import reactor.core.publisher.Mono;

public interface R2dbcEventOutboxRepository extends Repository<OutboxRow, UUID> {

	@Modifying
	@Query("""
		INSERT INTO simubank.domain_event_outbox (event_id, event_type, payload, occurred_at)
		VALUES (:id, :type, CAST(:payload AS jsonb), :occurred)
		""")
	Mono<Void> append(
		UUID id,
		String type,
		String payload,
		Instant occurred
	);

	@Query("""
		WITH candidate AS (
		    SELECT event_id
		    FROM simubank.domain_event_outbox
		    WHERE delivered_at IS NULL
		        AND failed_at IS NULL
		        AND available_at <= now()
		        AND (lease_until IS NULL
		        OR lease_until <= now())
		    ORDER BY occurred_at, event_id
		    LIMIT 1
		    FOR UPDATE SKIP LOCKED
		)
		UPDATE simubank.domain_event_outbox e
		SET lease_token = :lease,
		    lease_until = :deadline,
		    attempts = attempts+1
		FROM candidate c
		WHERE e.event_id = c.event_id
		RETURNING e.event_id, e.event_type, e.payload::text AS payload, e.attempts
		""")
	Mono<OutboxRow> claim(UUID lease, Instant deadline);

	@Modifying
	@Query("""
		UPDATE simubank.domain_event_outbox
		SET delivered_at = now(),
		    payload = '{}'::jsonb,
		    lease_token = NULL,
		    lease_until = NULL
		WHERE event_id = :id
		    AND lease_token = :lease
		    AND delivered_at IS NULL
		""")
	Mono<Void> delivered(UUID id, UUID lease);

	@Modifying
	@Query("""
		UPDATE simubank.domain_event_outbox
		SET available_at = :retry,
		    failed_at = CASE
		        WHEN attempts >= :max
		            AND event_type NOT IN ('user.deleted.v1', 'payment.sandbox-cleanup-requested.v1')
		        THEN now()
		        ELSE NULL
		    END,
		    last_failure = :failure,
		    lease_token = NULL,
		    lease_until = NULL
		WHERE event_id = :id
		    AND lease_token = :lease
		    AND delivered_at IS NULL
		""")
	Mono<Void> failed(
		UUID id,
		UUID lease,
		Instant retry,
		int max,
		String failure
	);

	@Modifying
	@Query("""
		UPDATE simubank.domain_event_outbox
		SET payload = '{}'::jsonb,
		    delivered_at = COALESCE(delivered_at, now()),
		    failed_at = NULL,
		    lease_token = NULL,
		    lease_until = NULL,
		    last_failure = NULL
		WHERE event_id <> :event
		    AND payload->>'userId' = :user
		    AND (lease_until IS NULL
		        OR lease_until <= now())
		""")
	Mono<Void> eraseOwned(UUID event, String user);

	@Modifying
	@Query("""
		UPDATE simubank.domain_event_outbox
		SET payload = (CASE
		        WHEN payload->>'sourceUserId' = :user THEN payload-'sourceUserId'
		        ELSE payload
		    END) - (CASE
		        WHEN payload->>'destinationUserId' = :user THEN 'destinationUserId'
		        ELSE '__no_field__'
		    END)
		WHERE event_type = 'account.transfer-completed.v1'
		    AND (payload->>'sourceUserId' = :user
		        OR payload->>'destinationUserId' = :user)
		    AND (lease_until IS NULL
		        OR lease_until <= now())
		""")
	Mono<Void> eraseTransferParties(String user);

	@Query("""
		SELECT count(*) AS total
		FROM simubank.domain_event_outbox
		WHERE event_id <> :event
		    AND (payload->>'userId' = :user
		        OR payload->>'sourceUserId' = :user
		    OR payload->>'destinationUserId' = :user)
		    AND lease_until > now()
		""")
	Mono<Long> countLeased(UUID event, String user);
}
