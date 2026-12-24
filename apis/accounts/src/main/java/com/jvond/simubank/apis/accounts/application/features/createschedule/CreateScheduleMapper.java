package com.jvond.simubank.apis.accounts.application.features.createschedule;

import java.util.UUID;
import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
final class CreateScheduleMapper {
    private CreateScheduleMapper() {}
    static CreateScheduleCommand toCommand(UUID userId, CreateScheduleRequest request) {
        return new CreateScheduleCommand(userId, request.idempotencyKey(), request.method(), request.destinationAccount(), request.amount(), request.description(), request.dueAt());
    }
    static CreateScheduleResponse toResponse(ScheduledPayment result) {
        return new CreateScheduleResponse(result.id(), result.method(), result.destinationAccount(), result.amount(), result.description(), result.dueAt(), result.status(), result.failureCode(), "BRL");
    }
}
