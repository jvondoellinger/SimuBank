package com.jvond.simubank.apis.accounts.domain.ports;

import com.jvond.simubank.apis.accounts.domain.aggregates.BankAccount;
import com.jvond.simubank.shared.accounts.AccountLedger.Operation;
import reactor.core.publisher.Mono;
import com.jvond.simubank.shared.accounts.PhoneKey;
import com.jvond.simubank.shared.accounts.RandomKey;
import java.util.UUID;
import java.util.List;

public interface AccountRepository {
	Mono<UUID> ownerOf(UUID accountId);

	Mono<UUID> ownerOfPhone(PhoneKey phone);

	Mono<UUID> ownerOfRandomKey(RandomKey key);

	Mono<Void> create(UUID userId, UUID clientId);

	Mono<BankAccount> findByUser(UUID userId);

	Mono<BankAccount> lockByUser(UUID userId);

	Mono<List<BankAccount>> lockTransfer(UUID userId, UUID destination);

	Mono<Long> entryAmount(UUID accountId, UUID reference, Operation operation);

	Mono<Void> writeEntry(
		BankAccount before,
		BankAccount after,
		UUID reference,
		Operation operation,
		long amount
	);

	Mono<Transfer> findTransfer(UUID reference);

	Mono<Void> recordTransfer(Transfer transfer);

	Mono<Void> remove(UUID userId);

	record Transfer(
		UUID id,
		UUID sourceAccount,
		UUID destinationAccount,
		long amount
	) {
	}
}
