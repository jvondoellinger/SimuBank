package com.jvond.simubank.apis.accounts.domain;

import com.jvond.simubank.apis.accounts.domain.aggregates.BankAccount;
import com.jvond.simubank.shared.money.Money;
import com.jvond.simubank.shared.accounts.AccountLedger.Operation;
import org.junit.jupiter.api.Test;
import com.jvond.simubank.apis.accounts.domain.valueobjects.SimulatedPhone;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class BankAccountTest {
	private BankAccount account() {
		return new BankAccount(
			UUID.randomUUID(),
			UUID.randomUUID(),
			new SimulatedPhone("00900000001"),
			0,
			0
		);
	}

	private Money brl(long amount) {
		return Money.brl(amount);
	}

	@Test
	void depositReserveCaptureAndRefundConserveAvailableBalance() {
		BankAccount funded = account().apply(Operation.DEPOSIT, brl(1000));
		BankAccount reserved = funded.apply(Operation.RESERVE, brl(400));
		assertEquals(1000, reserved.balance());
		assertEquals(600, reserved.available());
		BankAccount captured = reserved.apply(Operation.CAPTURE, brl(400));
		assertEquals(600, captured.balance());
		assertEquals(0, captured.reserved());
		assertEquals(1000, captured.apply(Operation.REFUND, brl(400)).available());
	}

	@Test
	void rejectsOverdraftAndNeverSpendsReservedFunds() {
		BankAccount funded = account().apply(Operation.DEPOSIT, brl(100)).apply(Operation.RESERVE, brl(70));
		assertThrows(IllegalArgumentException.class, () -> funded.apply(Operation.TRANSFER_DEBIT, brl(31)));
		assertEquals(100, funded.apply(Operation.RELEASE, brl(70)).available());
	}
}
