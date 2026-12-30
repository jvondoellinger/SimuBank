package com.jvond.simubank.apis.payments.application.features.createpix;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.commands.Command;
import java.util.UUID;
import com.jvond.simubank.shared.accounts.RecipientKey;

public record CreatePixCommand(
	UUID userId,
	UUID idempotencyKey,
	UUID destinationAccount,
	RecipientKey<?> recipient,
	long amount,
	String description
) implements Command<Payment> {
	@Override
	public String toString() {
		return "CreatePixCommand[redacted]";
	}
}
