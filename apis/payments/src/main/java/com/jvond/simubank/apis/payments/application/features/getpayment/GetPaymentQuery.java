package com.jvond.simubank.apis.payments.application.features.getpayment;

import java.util.UUID;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.queries.Query;

public record GetPaymentQuery(UUID userId, UUID id) implements Query<Payment> {
    @Override
    public String toString() {
        return "GetPaymentQuery[redacted]";
    }
}
