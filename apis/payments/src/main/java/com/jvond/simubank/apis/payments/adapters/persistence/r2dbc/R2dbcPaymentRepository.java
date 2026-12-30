package com.jvond.simubank.apis.payments.adapters.persistence.r2dbc;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

interface R2dbcPaymentRepository extends R2dbcRepository<PaymentRow, UUID> {

	@Modifying
	@Query("""
		UPDATE simubank.payments
		SET sender_id = NULL
		WHERE sender_id = :user
		""")
	Mono<Void> forgetSender(UUID user);

	@Modifying
	@Query("""
		UPDATE simubank.payments
		SET pix_code = :code,
		    pix_image = :image,
		    pix_expires_at = :expiry
		WHERE id = :id
		    AND peer_pix
		    AND status = 'PENDING'
		""")
	Mono<Void> storeInstructions(
		UUID id,
		String code,
		String image,
		Instant expiry
	);

	@Query("""
		SELECT id
		FROM simubank.payments
		WHERE peer_pix
		    AND status IN ('REQUIRES_ACTION', 'PROCESSING')
		    AND pix_expires_at <= now()
		ORDER BY pix_expires_at
		LIMIT :size
		""")
	Flux<UUID> expiredPix(int size);

	Mono<Void> deleteByUserId(UUID userId);

	@Modifying
	@Query("""
		INSERT INTO simubank.payments (id, user_id, method, direction, amount, description,
		    status, created_at, updated_at, peer_pix, sender_id)
		VALUES (:id, :user, :method, :direction, :amount, :description, :status, :now, :now,
		    :peer, :sender)
		ON CONFLICT (id)
		    DO NOTHING
		""")
	Mono<Integer> create(
		UUID id,
		UUID user,
		String method,
		String direction,
		long amount,
		String description,
		String status,
		Instant now,
		boolean peer,
		UUID sender
	);

	@Query("""
		SELECT *
		FROM simubank.payments
		WHERE id = :id
		FOR UPDATE
		""")
	Mono<PaymentRow> lock(UUID id);

	@Query("""
		SELECT *
		FROM simubank.payments
		WHERE intent_id = :intent
		FOR UPDATE
		""")
	Mono<PaymentRow> lockByIntent(String intent);

	@Query("""
		UPDATE simubank.payments
		SET expected_success = :expected
		WHERE id = :id
		RETURNING *
		""")
	Mono<PaymentRow> storeCardOutcome(UUID id, boolean expected);

	@Query("""
		WITH candidate AS (
		    SELECT id
		    FROM simubank.payments
		    WHERE status IN ('PENDING', 'REFUND_PENDING')
		        AND retry_at <= now()
		        AND (lease_until IS NULL
		        OR lease_until <= now())
		    ORDER BY retry_at, id
		    LIMIT 1
		    FOR UPDATE SKIP LOCKED
		)
		UPDATE simubank.payments p
		SET lease_token = :token,
		    lease_until = :lease,
		    attempts = attempts+1
		FROM candidate c
		WHERE p.id = c.id
		RETURNING p.*
		""")
	Mono<PaymentRow> claim(UUID token, Instant lease);

	@Query("""
		UPDATE simubank.payments
		SET status = :status,
		    pix_code = CASE WHEN :status = 'REQUIRES_ACTION' THEN pix_code END,
		    pix_image = CASE WHEN :status = 'REQUIRES_ACTION' THEN pix_image END,
		    actual_method = :actual,
		    intent_id = :intent,
		    session_id = :session,
		    action_url = :action,
		    refunded_amount = :refunded,
		    updated_at = now(),
		    version = version + 1,
		    lease_token = NULL,
		    lease_until = NULL,
		    retry_at = now(),
		    attempts = CASE
		        WHEN status <> :status
		        THEN 0
		        ELSE attempts
		    END
		WHERE id = :id
		    AND version = :version
		RETURNING *
		""")
	Mono<PaymentRow> changeStatus(
		UUID id,
		long version,
		String status,
		String actual,
		String intent,
		String session,
		String action,
		long refunded
	);

	@Modifying
	@Query("""
		UPDATE simubank.payments
		SET lease_token = NULL,
		    lease_until = NULL,
		    retry_at = :retry
		WHERE id = :id
		    AND lease_token = :token
		""")
	Mono<Void> retry(UUID id, UUID token, Instant retry);

	@Modifying
	@Query("""
		INSERT INTO simubank.stripe_events (event_id, payment_id)
		VALUES (:event, :payment)
		ON CONFLICT
		    DO NOTHING
		""")
	Mono<Integer> registerEvent(String event, UUID payment);

	@Query("""
		SELECT *
		FROM simubank.payments
		WHERE user_id = :user
		    AND status IN ('PENDING', 'REQUIRES_ACTION', 'PROCESSING', 'REVIEW_REQUIRED')
		    AND (intent_id IS NOT NULL
		        OR session_id IS NOT NULL)
		""")
	Flux<PaymentRow> unfinished(UUID user);
}
