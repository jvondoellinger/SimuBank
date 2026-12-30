package com.jvond.simubank.shared.payments;

import static org.junit.jupiter.api.Assertions.*;

import com.jvond.simubank.shared.events.PaymentStatusChanged;
import com.jvond.simubank.shared.events.ScheduledPaymentDue;
import com.jvond.simubank.shared.money.Money;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class PaymentContractsTest {
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void currencyRemainsAnIsoCodeOnTheWire() {
        var amount = Money.brl(1300);
        var json = mapper.readTree(mapper.writeValueAsString(amount));
        assertEquals("BRL", json.path("currency").asText());
        assertEquals(amount, mapper.treeToValue(json, Money.class));
    }

    @Test
    void existingOutboxMessagesRetainTheirWireValues() {
        var payment = mapper.readValue("""
                {"method":"PIX","actualMethod":"PIX","direction":"DEPOSIT","status":"SUCCEEDED",
                 "amount":1200,"refundedAmount":0,"version":1}
                """, PaymentStatusChanged.class);
        assertEquals(PaymentMethod.PIX, payment.method());
        assertEquals(PaymentDirection.DEPOSIT, payment.direction());
        assertEquals(PaymentStatus.SUCCEEDED, payment.status());
        var json = mapper.readTree(mapper.writeValueAsString(payment));
        assertEquals("PIX", json.path("method").asText());
        assertEquals("PIX", json.path("actualMethod").asText());
        assertEquals("DEPOSIT", json.path("direction").asText());
        assertEquals("SUCCEEDED", json.path("status").asText());
        var due = mapper.readValue("""
                {"method":"INTERNAL_TRANSFER","amount":1200}
                """, ScheduledPaymentDue.class);
        assertEquals(PaymentMethod.INTERNAL_TRANSFER, due.method());
    }

    @Test
    void providerCodesStayOpenForDynamicCheckout() {
        var actual = ActualPaymentMethod.fromNullable("NEW_WALLET");
        assertEquals("NEW_WALLET", ActualPaymentMethod.codeOf(actual));
        assertEquals(ActualPaymentMethod.of(PaymentMethod.BOLETO), new ActualPaymentMethod("BOLETO"));
        assertNull(ActualPaymentMethod.fromNullable(null));
        assertNull(ActualPaymentMethod.codeOf(null));
        assertThrows(IllegalArgumentException.class, () -> new ActualPaymentMethod(""));
        assertThrows(IllegalArgumentException.class, () -> new ActualPaymentMethod("X".repeat(33)));
    }
}
