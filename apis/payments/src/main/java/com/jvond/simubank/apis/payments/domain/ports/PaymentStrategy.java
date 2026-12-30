package com.jvond.simubank.apis.payments.domain.ports;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.valueobjects.PaymentIntent;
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
            String errorCode) {
        @Override
        public String toString() {
            return "ProviderResult[status=" + status + "]";
        }
    }
}
