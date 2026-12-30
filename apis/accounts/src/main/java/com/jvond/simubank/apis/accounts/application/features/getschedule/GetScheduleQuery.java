package com.jvond.simubank.apis.accounts.application.features.getschedule;

import java.util.UUID;
import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import com.jvond.simubank.shared.queries.Query;

public record GetScheduleQuery(UUID userId, UUID id) implements Query<ScheduledPayment> {
    @Override
    public String toString() {
        return "GetScheduleQuery[redacted]";
    }
}
