package com.jvond.simubank.apis.accounts.application.features.listschedules;

import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import com.jvond.simubank.shared.money.Money;
import java.util.List;
import java.util.UUID;

final class ListSchedulesMapper {
    private ListSchedulesMapper() {}
    static ListSchedulesQuery toQuery(UUID userId, int page, int size) {
        return new ListSchedulesQuery(userId, page, size);
    }
    static List<ListSchedulesResponse> toResponse(List<ScheduledPayment> result) {
        return result.stream()
                .map(item -> new ListSchedulesResponse(
                        item.id(),
                        item.method(),
                        item.destinationAccount(),
                        item.amount(),
                        item.description(),
                        item.dueAt(),
                        item.status(),
                        item.failureCode(),
                        Money.BRL))
                .toList();
    }
}
