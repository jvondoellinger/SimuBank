package com.jvond.simubank.apis.accounts.application.features.getschedule;

import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import com.jvond.simubank.shared.money.Money;
import java.util.UUID;

final class GetScheduleMapper {
    private GetScheduleMapper() {}
    static GetScheduleQuery toQuery(UUID userId, UUID id) {
        return new GetScheduleQuery(userId, id);
    }
    static GetScheduleResponse toResponse(ScheduledPayment result) {
        return new GetScheduleResponse(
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
