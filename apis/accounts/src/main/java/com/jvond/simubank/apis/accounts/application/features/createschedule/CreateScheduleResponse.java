package com.jvond.simubank.apis.accounts.application.features.createschedule;

import java.util.UUID;
import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import java.time.Instant;
public record CreateScheduleResponse(UUID id, ScheduledPayment.Method method, UUID destinationAccount, long amount, String description, Instant dueAt, ScheduledPayment.Status status, String failureCode, String currency) {
    @Override public String toString() { return "CreateScheduleResponse[redacted]"; }
}
