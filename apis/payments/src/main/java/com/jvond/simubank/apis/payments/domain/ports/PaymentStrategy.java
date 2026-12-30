package com.jvond.simubank.apis.payments.domain.ports;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.valueobjects.PaymentIntent;
import com.jvond.simubank.apis.payments.domain.valueobjects.PixCharge;
import reactor.core.publisher.Mono;

public interface PaymentStrategy {
	Payment.Method method();

	boolean enabled();

	Mono<ProviderResult> start(PaymentIntent intent);

	record ProviderResult(
		Payment.Status status,
		String intentId,
		String sessionId,
		String actionUrl,
		String errorCode,
		PixCharge pix
	) {
		public ProviderResult(
			Payment.Status status,
			String intentId,
			String sessionId,
			String actionUrl,
			String errorCode
		) {
			this(
				status,
				intentId,
				sessionId,
				actionUrl,
				errorCode,
				null
			);
		}

		@Override
		public String toString() {
			return "ProviderResult[status=" + status + "]";
		}
	}
}
