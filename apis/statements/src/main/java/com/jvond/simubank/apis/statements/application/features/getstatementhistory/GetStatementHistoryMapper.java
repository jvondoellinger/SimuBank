package com.jvond.simubank.apis.statements.application.features.getstatementhistory;

import java.util.UUID;
import com.jvond.simubank.apis.statements.domain.ports.StatementRepository;
import java.util.List;
final class GetStatementHistoryMapper {
    private GetStatementHistoryMapper() {
    }

    static GetStatementHistoryQuery toQuery(UUID userId, UUID reference) {
        return new GetStatementHistoryQuery(userId, reference);
    }

    static List<GetStatementHistoryResponse> toResponse(List<StatementRepository.Transition> result) {
        return result.stream()
            .map(item -> new GetStatementHistoryResponse(item.category(), item.version(), item.status(),
                item.refundedAmount(), item.occurredAt()))
            .toList();
    }
}
