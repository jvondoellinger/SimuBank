package com.jvond.simubank.apis.payments.application.features.createpix;

import java.util.UUID;
import com.jvond.simubank.shared.accounts.RecipientKey;

public record CreatePixRequest(
	UUID idempotencyKey,
	UUID destinationAccount,
	RecipientKey<?> recipient,
	long amount,
	String description
) {
	@Override
	public String toString() {
		return "CreatePixRequest[redacted]";
	}
}
