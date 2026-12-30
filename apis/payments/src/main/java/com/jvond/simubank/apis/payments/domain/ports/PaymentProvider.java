package com.jvond.simubank.apis.payments.domain.ports;

import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import reactor.core.publisher.Mono;
import java.util.UUID;

public interface PaymentProvider {
    Mono<ActualPaymentMethod> resolveActualMethod(String intentId);

    Mono<PaymentStrategy.ProviderResult> refund(Payment payment);

    Mono<Void> closeUnfinished(String intentId, String sessionId, UUID eventId);
}
