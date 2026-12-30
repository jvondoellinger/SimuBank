package com.jvond.simubank.apis.payments.domain.services;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment.Method;
import com.jvond.simubank.apis.payments.domain.ports.PaymentStrategy;
import com.jvond.simubank.apis.payments.domain.ports.PaymentStrategy.ProviderResult;
import com.jvond.simubank.apis.payments.domain.valueobjects.PaymentIntent;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import reactor.core.publisher.Mono;

public final class PaymentStrategies {
    private final Map<Method, PaymentStrategy> strategies;

    public PaymentStrategies(List<PaymentStrategy> implementations) {
        var registry = new EnumMap<Method, PaymentStrategy>(Method.class);
        for (PaymentStrategy strategy : implementations) {
            if (registry.putIfAbsent(strategy.method(), strategy) != null) {
                throw new IllegalStateException("Duplicate payment strategy for " + strategy.method());
            }
        }
        for (Method method : Method.values()) {
            if (!registry.containsKey(method)) {
                throw new IllegalStateException("Missing payment strategy for " + method);
            }
        }
        this.strategies = Map.copyOf(registry);
    }

    public Map<Method, Boolean> availability() {
        var result = new EnumMap<Method, Boolean>(Method.class);
        strategies.forEach((method, strategy) -> result.put(method, strategy.enabled()));
        return Map.copyOf(result);
    }

    public boolean enabled(Method method) {
        return strategies.get(method).enabled();
    }

    // Availability gates new requests. A retry must preserve the original provider request.
    public Mono<ProviderResult> start(PaymentIntent intent) {
        return Mono.defer(() -> strategies.get(intent.method()).start(intent));
    }
}
