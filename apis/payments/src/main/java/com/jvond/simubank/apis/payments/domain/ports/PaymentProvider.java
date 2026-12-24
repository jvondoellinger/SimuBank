package com.jvond.simubank.apis.payments.domain.ports;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import reactor.core.publisher.Mono;
import java.util.UUID;

public interface PaymentProvider {
    Mono<String> resolveActualMethod(String intentId);
    Mono<PaymentStrategy.ProviderResult> refund(Payment payment);
    Mono<Void> closeUnfinished(String intentId,String sessionId,UUID eventId);
}
