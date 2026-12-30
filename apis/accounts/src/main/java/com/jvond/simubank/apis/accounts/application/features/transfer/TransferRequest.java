package com.jvond.simubank.apis.accounts.application.features.transfer;

import java.util.UUID;
import com.jvond.simubank.shared.accounts.RecipientKey;

public record TransferRequest(
	UUID destinationAccount,
	RecipientKey<?> recipient,
	UUID reference,
	long amount
) {
}
