package com.jvond.simubank.apis.accounts.application.features.listschedules;

import java.util.UUID;
import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import java.util.List;
import com.jvond.simubank.shared.queries.Query;

public record ListSchedulesQuery(UUID userId, int page, int size) implements Query<List<ScheduledPayment>> {
    @Override
    public String toString() {
        return "ListSchedulesQuery[redacted]";
    }
}
