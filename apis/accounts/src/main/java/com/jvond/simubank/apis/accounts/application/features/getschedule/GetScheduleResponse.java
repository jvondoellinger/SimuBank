package com.jvond.simubank.apis.accounts.application.features.getschedule;

import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import com.jvond.simubank.shared.payments.PaymentMethod;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

public record GetScheduleResponse(
        UUID id,
        PaymentMethod method,
        UUID destinationAccount,
        long amount,
        String description,
        Instant dueAt,
        ScheduledPayment.Status status,
        String failureCode,
        Currency currency) {
    @Override public String toString() { return "GetScheduleResponse[redacted]"; }
}
