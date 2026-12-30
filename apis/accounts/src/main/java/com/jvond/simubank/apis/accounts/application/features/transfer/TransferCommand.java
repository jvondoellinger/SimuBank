package com.jvond.simubank.apis.accounts.application.features.transfer;

import java.util.UUID;
import com.jvond.simubank.shared.accounts.RecipientKey;
import com.jvond.simubank.shared.commands.Command;

public record TransferCommand(
	UUID userId,
	UUID destinationAccount,
	RecipientKey<?> recipient,
	UUID reference,
	long amount
) implements Command<UUID> {
}
