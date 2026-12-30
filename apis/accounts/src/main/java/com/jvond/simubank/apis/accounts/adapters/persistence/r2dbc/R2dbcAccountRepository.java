package com.jvond.simubank.apis.accounts.adapters.persistence.r2dbc;

import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

interface R2dbcAccountRepository extends R2dbcRepository<AccountRow, UUID> {

	Mono<AccountRow> findByUserId(UUID userId);

	Mono<AccountRow> findByPhone(String phone);

	Mono<AccountRow> findByRandomKey(UUID randomKey);

	Mono<Void> deleteByUserId(UUID userId);

	@Modifying
	@Query("""
		INSERT INTO simubank.bank_accounts (id, user_id, client_id)
		VALUES (:id, :user, :client)
		ON CONFLICT (user_id)
		    DO NOTHING
		""")
	Mono<Void> open(UUID id, UUID user, UUID client);

	@Query("""
		SELECT *
		FROM simubank.bank_accounts
		WHERE user_id = :user
		FOR UPDATE
		""")
	Mono<AccountRow> lockByUser(UUID user);

	@Query("""
		SELECT *
		FROM simubank.bank_accounts
		WHERE user_id = :user
		    OR id = :destination
		ORDER BY id
		FOR UPDATE
		""")
	Flux<AccountRow> lockTransfer(UUID user, UUID destination);

	@Query("""
		SELECT amount
		FROM simubank.account_entries
		WHERE account_id = :account
		    AND reference_id = :reference
		    AND operation = :operation
		""")
	Mono<Long> entryAmount(UUID account, UUID reference, String operation);

	@Modifying
	@Query("""
		UPDATE simubank.bank_accounts
		SET balance = :balance,
		    reserved = :reserved
		WHERE id = :id
		""")
	Mono<Integer> updateBalance(UUID id, long balance, long reserved);

	@Modifying
	@Query("""
		INSERT INTO simubank.account_entries (account_id, reference_id, operation, amount,
		    balance_delta, reserved_delta)
		VALUES (:account, :reference, :operation, :amount, :balance, :reserved)
		""")
	Mono<Void> appendEntry(
		UUID account,
		UUID reference,
		String operation,
		long amount,
		long balance,
		long reserved
	);
}
