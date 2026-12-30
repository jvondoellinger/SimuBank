package com.jvond.simubank.apis.accounts.application.features.createschedule;

import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import com.jvond.simubank.shared.money.Money;
import java.util.UUID;

final class CreateScheduleMapper {
    private CreateScheduleMapper() {}
    static CreateScheduleCommand toCommand(UUID userId, CreateScheduleRequest request) {
        return new CreateScheduleCommand(userId, request.idempotencyKey(), request.method(), request.destinationAccount(), request.amount(), request.description(), request.dueAt());
    }
    static CreateScheduleResponse toResponse(ScheduledPayment result) {
        return new CreateScheduleResponse(
                result.id(),
                result.method(),
                result.destinationAccount(),
                result.amount(),
                result.description(),
                result.dueAt(),
                result.status(),
                result.failureCode(),
                Money.BRL);
    }
}
