package com.jvond.simubank.apis.accounts.application.features.createschedule;

import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import com.jvond.simubank.shared.payments.PaymentMethod;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

public record CreateScheduleResponse(
        UUID id,
        PaymentMethod method,
        UUID destinationAccount,
        long amount,
        String description,
        Instant dueAt,
        ScheduledPayment.Status status,
        String failureCode,
        Currency currency) {
    @Override public String toString() { return "CreateScheduleResponse[redacted]"; }
}
