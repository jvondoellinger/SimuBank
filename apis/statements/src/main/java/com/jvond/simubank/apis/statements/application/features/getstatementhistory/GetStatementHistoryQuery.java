package com.jvond.simubank.apis.statements.application.features.getstatementhistory;

import java.util.UUID;
import com.jvond.simubank.apis.statements.domain.ports.StatementRepository;
import java.util.List;
import com.jvond.simubank.shared.queries.Query;

public record GetStatementHistoryQuery(UUID userId, UUID reference)
    implements
        Query<List<StatementRepository.Transition>> {
}
