package com.jvond.simubank.apis.payments.application.features.cancelpix;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.commands.Command;
import java.util.UUID;

public record CancelPixCommand(
	UUID userId,
	UUID id
) implements Command<Payment> {
	@Override
	public String toString() {
		return "CancelPixCommand[redacted]";
	}
}
