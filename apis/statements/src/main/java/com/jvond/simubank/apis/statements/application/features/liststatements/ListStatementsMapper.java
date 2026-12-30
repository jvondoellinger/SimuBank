package com.jvond.simubank.apis.statements.application.features.liststatements;

import com.jvond.simubank.apis.statements.application.StatementService;
import com.jvond.simubank.shared.money.Money;
import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import java.util.UUID;

final class ListStatementsMapper {
    private ListStatementsMapper() {}
    static ListStatementsQuery toQuery(UUID userId, int page, int size) {
        return new ListStatementsQuery(userId, page, size);
    }
    static ListStatementsResponse toResponse(StatementService.Page result) {
        var entries = result.items().stream()
                .map(entry -> new StatementEntryResponse(
                        entry.referenceId(),
                        entry.category(),
                        entry.method(),
                        ActualPaymentMethod.codeOf(entry.actualMethod()),
                        entry.direction(),
                        entry.amount(),
                        entry.refundedAmount(),
                        entry.status(),
                        entry.description(),
                        entry.createdAt(),
                        entry.updatedAt(),
                        Money.BRL))
                .toList();
        return new ListStatementsResponse(entries, result.page(), result.size(), result.total());
    }
}
