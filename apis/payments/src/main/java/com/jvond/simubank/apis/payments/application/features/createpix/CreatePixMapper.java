package com.jvond.simubank.apis.payments.application.features.createpix;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.money.Money;
import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import java.util.UUID;

final class CreatePixMapper {
	private CreatePixMapper() {
	}

	static CreatePixCommand toCommand(UUID userId, CreatePixRequest request) {
		return new CreatePixCommand(
			userId,
			request.idempotencyKey(),
			request.destinationAccount(),
			request.recipient(),
			request.amount(),
			request.description()
		);
	}

	static CreatePixResponse toResponse(Payment result) {
		boolean show = result.hasInstructions();

		return new CreatePixResponse(
			result.id(),
			result.method(),
			ActualPaymentMethod.codeOf(result.actualMethod()),
			result.direction(),
			result.amount(),
			result.description(),
			result.status(),
			result.pix() == null || show ? result.actionUrl() : null,
			result.refundedAmount(),
			result.createdAt(),
			result.updatedAt(),
			Money.BRL,
			show ? result.pix().copyPaste() : null,
			show ? result.pix().qrCodeUrl() : null,
			result.pix() == null ? null : result.pix().expiresAt()
		);
	}
}
