package com.jvond.simubank.apis.statements.application.features.liststatements;

import java.util.UUID;
import com.jvond.simubank.apis.statements.application.StatementService;
final class ListStatementsMapper {
    private ListStatementsMapper() {}
    static ListStatementsQuery toQuery(UUID userId, int page, int size) {
        return new ListStatementsQuery(userId, page, size);
    }
    static ListStatementsResponse toResponse(StatementService.Page result) {
        return new ListStatementsResponse(result.items().stream().map(entry -> new StatementEntryResponse(entry.referenceId(), entry.category(), entry.method(), entry.actualMethod(), entry.direction(), entry.amount(), entry.refundedAmount(), entry.status(), entry.description(), entry.createdAt(), entry.updatedAt(), "BRL")).toList(), result.page(), result.size(), result.total());
    }
}
