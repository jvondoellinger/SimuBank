package com.jvond.simubank.apis.accounts.adapters.persistence.r2dbc;

import com.jvond.simubank.apis.accounts.domain.aggregates.BankAccount;
import com.jvond.simubank.apis.accounts.domain.valueobjects.SimulatedPhone;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table(name = "bank_accounts", schema = "simubank")
record AccountRow(
	@Id UUID id,
	UUID userId,
	String simulatedPhone,
	long balance,
	long reserved
) {
	BankAccount toDomain() {
		return new BankAccount(
			id,
			userId,
			new SimulatedPhone(simulatedPhone),
			balance,
			reserved
		);
	}

	@Override
	public String toString() {
		return "AccountRow[redacted]";
	}
}
