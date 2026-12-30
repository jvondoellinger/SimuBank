package com.jvond.simubank.apis.payments.domain.valueobjects;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment.Method;
import com.jvond.simubank.shared.money.Money;
import java.util.Objects;
import java.util.UUID;

public record PaymentIntent(
	UUID id,
	Method method,
	Money amount,
	Boolean expectedSuccess,
	boolean peerPix
) {
	public PaymentIntent(
		UUID id,
		Method method,
		Money amount,
		Boolean expectedSuccess
	) {
		this(
			id,
			method,
			amount,
			expectedSuccess,
			false
		);
	}

	public PaymentIntent {
		Objects.requireNonNull(id);

		if (peerPix && method != Method.PIX) {
			throw new IllegalArgumentException("INVALID_PIX_INTENT");
		}

		Objects.requireNonNull(method);
		Objects.requireNonNull(amount).requirePositive();

		if (method.simulatedCard() != (expectedSuccess != null)) {
			throw new IllegalArgumentException("INVALID_PAYMENT_OUTCOME");
		}
	}

	@Override
	public String toString() {
		return "PaymentIntent[id=" + id + ",method=" + method + "]";
	}
}
