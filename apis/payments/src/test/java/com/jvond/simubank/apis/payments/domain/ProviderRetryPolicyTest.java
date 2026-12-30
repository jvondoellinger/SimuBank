package com.jvond.simubank.apis.payments.domain;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.valueobjects.ProviderRetryPolicy;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class ProviderRetryPolicyTest {
    private final Instant now = Instant.parse("2026-12-24T00:00:00Z");
    private final ProviderRetryPolicy policy = new ProviderRetryPolicy(20, Duration.ofHours(20));

    @Test
    void stopsBeforeTheProviderCanRecreateTheSamePayment() {
        assertTrue(policy.allows(payment(Payment.Status.PENDING, now.minus(Duration.ofHours(19)), now), 20, now));
        assertFalse(policy.allows(payment(Payment.Status.PENDING, now.minus(Duration.ofHours(20)), now), 1, now));
        assertFalse(policy.allows(payment(Payment.Status.PENDING, now, now), 21, now));
        assertThrows(IllegalArgumentException.class, () -> new ProviderRetryPolicy(20, Duration.ofHours(24)));
    }

    @Test
    void refundUsesItsOwnRetryWindow() {
        assertTrue(
            policy.allows(payment(Payment.Status.REFUND_PENDING, now.minus(Duration.ofDays(10)), now), 1, now));
    }

    private Payment payment(Payment.Status status, Instant created, Instant updated) {
        return new Payment(UUID.randomUUID(), UUID.randomUUID(), Payment.Method.CARD, Payment.Direction.DEPOSIT,
            1000, "Test", status, true, null, null, null, null, 0, 0, created, updated);
    }
}
