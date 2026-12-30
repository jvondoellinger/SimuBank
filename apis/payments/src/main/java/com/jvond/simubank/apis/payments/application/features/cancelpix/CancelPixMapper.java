package com.jvond.simubank.apis.payments.application.features.cancelpix;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.money.Money;
import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import java.util.UUID;

final class CancelPixMapper {
	private CancelPixMapper() {
	}

	static CancelPixCommand toCommand(UUID userId, UUID id) {
		return new CancelPixCommand(userId, id);
	}

	static CancelPixResponse toResponse(Payment result) {
		return new CancelPixResponse(
			result.id(),
			result.method(),
			ActualPaymentMethod.codeOf(result.actualMethod()),
			result.direction(),
			result.amount(),
			result.description(),
			result.status(),
			result.actionUrl(),
			result.refundedAmount(),
			result.createdAt(),
			result.updatedAt(),
			Money.BRL
		);
	}
}
