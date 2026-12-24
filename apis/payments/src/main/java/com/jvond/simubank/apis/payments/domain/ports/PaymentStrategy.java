package com.jvond.simubank.apis.payments.domain.ports;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import reactor.core.publisher.Mono;

public interface PaymentStrategy {
    Payment.Method method();
    boolean enabled();
    Mono<ProviderResult> start(Payment payment);
    record ProviderResult(Payment.Status status,String intentId,String sessionId,String actionUrl,String errorCode) {
        @Override public String toString(){return "ProviderResult[status="+status+"]";}
    }
}
