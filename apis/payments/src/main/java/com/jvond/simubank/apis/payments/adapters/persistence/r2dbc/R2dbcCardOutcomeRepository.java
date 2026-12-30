package com.jvond.simubank.apis.payments.adapters.persistence.r2dbc;

import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Mono;

interface R2dbcCardOutcomeRepository extends R2dbcRepository<CardOutcomeRow, UUID> {

	@Modifying
	@Query("""
		INSERT INTO simubank.card_roulette (user_id)
		VALUES (:user)
		ON CONFLICT
		    DO NOTHING
		""")
	Mono<Void> initialize(UUID user);

	@Query("""
		SELECT *
		FROM simubank.card_roulette
		WHERE user_id = :user
		FOR UPDATE
		""")
	Mono<CardOutcomeRow> lock(UUID user);

	@Modifying
	@Query("""
		UPDATE simubank.card_roulette
		SET next_success = :next
		WHERE user_id = :user
		""")
	Mono<Void> setNext(UUID user, Boolean next);
}
