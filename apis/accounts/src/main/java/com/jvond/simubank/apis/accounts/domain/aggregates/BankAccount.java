package com.jvond.simubank.apis.accounts.domain.aggregates;

import com.jvond.simubank.shared.accounts.AccountLedger.Operation;
import com.jvond.simubank.shared.money.Money;
import com.jvond.simubank.shared.accounts.PhoneKey;
import java.util.UUID;

public record BankAccount(
	UUID id,
	UUID userId,
	PhoneKey phone,
	UUID randomKey,
	long balance,
	long reserved
) {
	public BankAccount {
		if (id == null || userId == null || phone == null || randomKey == null || balance < 0 || reserved < 0
			|| reserved > balance) {
			throw new IllegalArgumentException("INVALID_ACCOUNT_STATE");
		}
	}

	public long available() {
		return balance - reserved;
	}

	public BankAccount apply(Operation operation, Money amount) {
		if (!Money.BRL.equals(amount.currency())) {
			throw new IllegalArgumentException("INVALID_ACCOUNT_CURRENCY");
		}

		long value = amount.requirePositive().minorUnits();

		return switch (operation) {
			case RESERVE -> {
				requireAvailable(value);
				yield new BankAccount(
					id,
					userId,
					phone,
					randomKey,
					balance,
					Math.addExact(reserved, value)
				);
			}
			case CAPTURE -> {
				requireReserved(value);
				yield new BankAccount(
					id,
					userId,
					phone,
					randomKey,
					balance - value,
					reserved - value
				);
			}
			case RELEASE -> {
				requireReserved(value);
				yield new BankAccount(
					id,
					userId,
					phone,
					randomKey,
					balance,
					reserved - value
				);
			}
			case DEPOSIT, REFUND, TRANSFER_CREDIT -> new BankAccount(
				id,
				userId,
				phone,
				randomKey,
				Math.addExact(balance, value),
				reserved
			);
			case REVERSE_DEPOSIT, TRANSFER_DEBIT -> {
				requireAvailable(value);
				yield new BankAccount(
					id,
					userId,
					phone,
					randomKey,
					balance - value,
					reserved
				);
			}
		};
	}

	private void requireAvailable(long amount) {
		if (available() < amount) {
			throw new IllegalArgumentException("INSUFFICIENT_ACCOUNT_FUNDS");
		}
	}

	private void requireReserved(long amount) {
		if (reserved < amount) {
			throw new IllegalArgumentException("INSUFFICIENT_RESERVED_FUNDS");
		}
	}
}
