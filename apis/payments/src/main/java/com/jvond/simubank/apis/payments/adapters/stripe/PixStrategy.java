package com.jvond.simubank.apis.payments.adapters.stripe;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment.Method;
import com.jvond.simubank.apis.payments.domain.ports.PaymentStrategy;
import com.jvond.simubank.apis.payments.domain.valueobjects.PaymentIntent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
final class PixStrategy implements PaymentStrategy {
	private final StripeCheckout checkout;
	private final StripePix peer;
	private final boolean allowed;

	PixStrategy(
		StripeCheckout checkout,
		StripePix peer,
		@Value("${banking.payments.methods.pix:true}") boolean allowed
	) {
		this.checkout = checkout;
		this.peer = peer;
		this.allowed = allowed;
	}

	@Override
	public Method method() {
		return Method.PIX;
	}

	@Override
	public boolean enabled() {
		return allowed && checkout.configured();
	}

	@Override
	public Mono<ProviderResult> start(PaymentIntent intent) {
		if (intent.peerPix()) {
			return peer.start(intent);
		}

		return checkout.start(intent, StripeCheckout.Method.CARD, StripeCheckout.Method.BOLETO);
	}
}
