package com.jvond.simubank.apis.payments.adapters.stripe;

import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import com.jvond.simubank.shared.payments.PaymentMethod;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment.Status;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

class StripePaymentProviderTest {
    private final StripeSandboxGateway gateway = mock(StripeSandboxGateway.class);
    private final StripePaymentProvider provider = new StripePaymentProvider(gateway);
    private final JsonMapper mapper = JsonMapper.builder().build();

    @ParameterizedTest
    @CsvSource({"succeeded,REFUNDED", "pending,REFUND_PENDING", "failed,REVIEW_REQUIRED"})
    void refundsOnlyTheRemainingAmountWithASeparateIdempotencyKey(String status, Status expected) {
        var id = UUID.randomUUID();
        var payment = new Payment(
                id, UUID.randomUUID(), Payment.Method.CARD, Payment.Direction.PURCHASE,
                800, "Example", Status.REFUND_PENDING, true, ActualPaymentMethod.of(PaymentMethod.CREDIT_CARD), "pi_test",
                null, null, 100, 2, Instant.now(), Instant.now());
        var result = mapper.createObjectNode().put("status", status);
        when(gateway.post(eq("/refunds"), eq("refund-" + id), argThat(form ->
                "700".equals(form.getFirst("amount")) && "pi_test".equals(form.getFirst("payment_intent")))))
                .thenReturn(Mono.just(result));

        var refund = provider.refund(payment).block();
        assertEquals(expected, refund.status());
        assertEquals("pi_test", refund.intentId());
    }

    @Test
    void resolvesTheEffectiveWalletBeforeCardFunding() {
        when(gateway.configured()).thenReturn(true);
        var result = mapper.readTree("""
                {"latest_charge":{"payment_method_details":{
                    "type":"card","card":{"funding":"debit","wallet":{"type":"apple_pay"}}}}}
                """);
        when(gateway.get(any())).thenReturn(Mono.just(result));

        assertEquals("APPLE_PAY", provider.resolveActualMethod("pi_test").block().value());
    }

    @Test
    void cleanupOnlyExpiresOpenSessionsAndSkipsSettledIntents() {
        var event = UUID.randomUUID();
        when(gateway.configured()).thenReturn(true);
        when(gateway.get(any())).thenReturn(
                Mono.just(mapper.readTree("{\"status\":\"open\"}")),
                Mono.just(mapper.readTree("{\"status\":\"succeeded\"}")));
        when(gateway.post(eq("/checkout/sessions/cs_test_1/expire"), eq("erase-" + event), any()))
                .thenReturn(Mono.just(mapper.readTree("{\"livemode\":false}")));

        provider.closeUnfinished(null, "cs_test_1", event).block();
        provider.closeUnfinished("pi_test", null, event).block();
        verify(gateway, times(1)).post(anyString(), anyString(), any());
    }
}
