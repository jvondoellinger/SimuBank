package com.jvond.simubank.apis.payments.application;

import static org.junit.jupiter.api.Assertions.*;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.money.Money;
import com.jvond.simubank.shared.payments.PaymentDirection;
import com.jvond.simubank.shared.payments.PaymentMethod;
import com.jvond.simubank.shared.payments.PaymentStatus;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class PaymentContractMappingTest {
    @Test
    void everyDomainValueIsRepresentableInTheSharedEvent() {
        for (var method : Payment.Method.values()) {
            assertEquals(method.name(), PaymentMethod.valueOf(method.name()).name());
        }
        for (var direction : Payment.Direction.values()) {
            assertEquals(direction.name(), PaymentDirection.valueOf(direction.name()).name());
        }
        for (var status : Payment.Status.values()) {
            assertEquals(status.name(), PaymentStatus.valueOf(status.name()).name());
        }
    }

    @Test
    void providerCurrencyIsNormalizedAtTheBoundary() {
        var json = JsonMapper.builder().build().readTree("""
                {"livemode":false,"id":"evt_test","type":"payment_intent.succeeded",
                 "data":{"object":{"id":"pi_test","currency":"brl","amount":1200}}}
                """);
        assertEquals(Money.BRL, StripeEvent.parse(json).currency());
    }
}
