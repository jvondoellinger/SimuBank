package com.jvond.simubank.apis.accounts.application.features.createschedule;

import com.jvond.simubank.shared.payments.PaymentMethod;
import java.util.UUID;
import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import java.time.Instant;
import com.jvond.simubank.shared.commands.Command;

public record CreateScheduleCommand(
    UUID userId,
    UUID idempotencyKey,
    PaymentMethod method,
    UUID destinationAccount,
    long amount,
    String description,
    Instant dueAt) implements Command<ScheduledPayment> {
    @Override
    public String toString() {
        return "CreateScheduleCommand[redacted]";
    }
}
