package com.jvond.simubank.apis.payments.application.features.createpix;

import java.util.UUID;

public record CreatePixRequest(
	UUID idempotencyKey,
	UUID destinationAccount,
	long amount,
	String description
) {
	@Override
	public String toString() {
		return "CreatePixRequest[redacted]";
	}
}
