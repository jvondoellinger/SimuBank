package com.jvond.simubank.apis.accounts.application.features.transfer;

import java.util.UUID;

final class TransferMapper {
	private TransferMapper() {
	}

	static TransferCommand toCommand(UUID userId, TransferRequest request) {
		return new TransferCommand(
			userId,
			request.destinationAccount(),
			request.recipient(),
			request.reference(),
			request.amount()
		);
	}

	static TransferResponse toResponse(UUID result) {
		return new TransferResponse(result);
	}
}
