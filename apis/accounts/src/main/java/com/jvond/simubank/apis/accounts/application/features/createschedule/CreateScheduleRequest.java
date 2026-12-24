package com.jvond.simubank.apis.accounts.application.features.createschedule;

import java.util.UUID;
import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import java.time.Instant;
public record CreateScheduleRequest(UUID idempotencyKey, ScheduledPayment.Method method, UUID destinationAccount, long amount, String description, Instant dueAt) {
    @Override public String toString() { return "CreateScheduleRequest[redacted]"; }
}
