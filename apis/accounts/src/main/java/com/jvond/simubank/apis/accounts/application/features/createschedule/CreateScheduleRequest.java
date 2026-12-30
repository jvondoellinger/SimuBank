package com.jvond.simubank.apis.accounts.application.features.createschedule;

import com.jvond.simubank.shared.payments.PaymentMethod;
import java.util.UUID;
import java.time.Instant;
public record CreateScheduleRequest(
    UUID idempotencyKey,
    PaymentMethod method,
    UUID destinationAccount,
    long amount,
    String description,
    Instant dueAt) {
    @Override
    public String toString() {
        return "CreateScheduleRequest[redacted]";
    }
}
