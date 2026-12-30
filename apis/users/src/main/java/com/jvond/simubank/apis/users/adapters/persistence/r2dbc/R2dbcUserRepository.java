package com.jvond.simubank.apis.users.adapters.persistence.r2dbc;

import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.Modifying;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.time.Instant;
import java.util.UUID;

public interface R2dbcUserRepository extends R2dbcRepository<UserR2dbcEntity, UUID> {
	Mono<UserR2dbcEntity> findByEmail(String email);

	Mono<Boolean> existsByEmail(String email);

	Flux<UserR2dbcEntity> findByStatus(UserStatus status);

	Flux<UserR2dbcEntity> findByStatusAndDeletionScheduledAtLessThanEqual(UserStatus status, Instant cutoff);

	@Query("""
		SELECT *
		FROM simubank.users
		ORDER BY created_at, id
		LIMIT :limit
		OFFSET :offset
		""")
	Flux<UserR2dbcEntity> findPage(int limit, long offset);

	@Query("""
		SELECT *
		FROM simubank.users
		WHERE status = :status
		ORDER BY created_at, id
		LIMIT :limit
		OFFSET :offset
		""")
	Flux<UserR2dbcEntity> findPageByStatus(String status, int limit, long offset);

	@Query(
		"""
			SELECT *
			FROM simubank.users
			WHERE status = 'DELETION_SCHEDULED'
			    AND deletion_scheduled_at <= :cutoff
			ORDER BY deletion_scheduled_at, id
			LIMIT :limit
			"""
	)
	Flux<UserR2dbcEntity> findDueBatch(Instant cutoff, int limit);

	@Query("""
		SELECT *
		FROM simubank.users
		WHERE id = :id
		FOR UPDATE
		""")
	Mono<UserR2dbcEntity> lockById(UUID id);

	@Query("""
		SELECT *
		FROM simubank.users
		WHERE email = :email
		FOR UPDATE
		""")
	Mono<UserR2dbcEntity> lockByEmail(String email);

	@Modifying
	@Query(
		"""
			DELETE FROM simubank.users
			WHERE id = :id
			    AND version = :version
			    AND status = 'DELETION_SCHEDULED'
			    AND deletion_scheduled_at <= :cutoff
			"""
	)
	Mono<Integer> deleteIfDue(UUID id, Long version, Instant cutoff);
}
