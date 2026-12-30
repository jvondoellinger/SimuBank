package com.jvond.simubank.apis.payments.adapters.stripe;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment.Method;
import com.jvond.simubank.apis.payments.domain.ports.PaymentStrategy;
import com.jvond.simubank.apis.payments.domain.valueobjects.PaymentIntent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
final class DynamicCheckoutStrategy implements PaymentStrategy {
    private final StripeCheckout checkout;
    private final boolean allowed;

    DynamicCheckoutStrategy(
            StripeCheckout checkout,
            @Value("${banking.payments.methods.dynamic-checkout:true}") boolean allowed) {
        this.checkout = checkout;
        this.allowed = allowed;
    }

    @Override
    public Method method() {
        return Method.DYNAMIC_CHECKOUT;
    }

    @Override
    public boolean enabled() {
        return allowed && checkout.configured();
    }

    @Override
    public Mono<ProviderResult> start(PaymentIntent intent) {
        return checkout.start(intent, StripeCheckout.Method.CARD);
    }
}
