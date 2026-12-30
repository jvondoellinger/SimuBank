package com.jvond.simubank.apis.accounts.adapters.persistence.r2dbc;

import com.jvond.simubank.apis.accounts.domain.ports.AccountRepository;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table(name = "account_transfers", schema = "simubank")
record TransferRow(
	@Id UUID id,
	UUID sourceAccount,
	UUID destinationAccount,
	long amount
) {
	AccountRepository.Transfer toDomain() {
		return new AccountRepository.Transfer(
			id,
			sourceAccount,
			destinationAccount,
			amount
		);
	}

	@Override
	public String toString() {
		return "TransferRow[redacted]";
	}
}
