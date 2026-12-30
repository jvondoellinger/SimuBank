package com.jvond.simubank.apis.clients.adapters.persistence.r2dbc;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Mono;

interface R2dbcClientChangeRepository extends R2dbcRepository<ChangeRow, UUID> {

	Mono<Boolean> existsByRequestIdAndUserIdAndExpiresAtAfter(UUID requestId, UUID userId, Instant now);

	Mono<Void> deleteByExpiresAtLessThanEqual(Instant now);

	@Query("""
		INSERT INTO simubank.client_change_limits (client_id, window_start, requests, last_request_at)
		VALUES (:client, :now, 1, :now)
		ON CONFLICT (client_id)
		DO UPDATE
		SET requests = CASE
		        WHEN client_change_limits.window_start <= :cutoff
		        THEN 1
		        ELSE client_change_limits.requests + 1
		    END,
		    window_start = CASE
		        WHEN client_change_limits.window_start <= :cutoff
		        THEN :now
		        ELSE client_change_limits.window_start
		    END,
		    last_request_at = :now
		WHERE (client_change_limits.window_start <= :cutoff
		    OR client_change_limits.requests < :max)
		    AND client_change_limits.last_request_at <= :minimum
		RETURNING client_id
		""")
	Mono<UUID> acquire(
		UUID client,
		Instant now,
		Instant cutoff,
		int max,
		Instant minimum
	);

	@Modifying
	@Query("""
		INSERT INTO simubank.client_changes (request_id, client_id, user_id, contact_version,
		    proposed, created_at, expires_at, attempts)
		VALUES (:request, :client, :user, :version, CAST(:proposed AS jsonb), :created,
		    :expires, 0)
		ON CONFLICT (client_id)
		DO UPDATE
		SET request_id = EXCLUDED.request_id,
		    contact_version = EXCLUDED.contact_version,
		    proposed = EXCLUDED.proposed,
		    created_at = EXCLUDED.created_at,
		    expires_at = EXCLUDED.expires_at,
		    attempts = 0
		""")
	Mono<Void> replace(
		UUID request,
		UUID client,
		UUID user,
		long version,
		String proposed,
		Instant created,
		Instant expires
	);

	@Query("""
		SELECT *, proposed::text AS proposal
		FROM simubank.client_changes
		WHERE request_id = :request
		    AND user_id = :user
		FOR UPDATE
		""")
	Mono<ChangeRow> lock(UUID request, UUID user);

	@Modifying
	@Query("""
		UPDATE simubank.client_changes
		SET attempts = attempts+1
		WHERE request_id = :request
		""")
	Mono<Void> failedAttempt(UUID request);
}
