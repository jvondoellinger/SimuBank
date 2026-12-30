package com.jvond.simubank.apis.accounts.application.features.transfer;

import java.util.UUID;

public record TransferRequest(
	UUID destinationAccount,
	UUID reference,
	long amount
) {
}
