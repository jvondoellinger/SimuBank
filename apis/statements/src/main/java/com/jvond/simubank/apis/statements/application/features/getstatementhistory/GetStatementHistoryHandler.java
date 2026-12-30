package com.jvond.simubank.apis.statements.application.features.getstatementhistory;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.statements.domain.ports.StatementRepository;
import java.util.List;
import com.jvond.simubank.apis.statements.application.StatementService;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;

@Component
public final class GetStatementHistoryHandler implements QueryHandler<List<StatementRepository.Transition>> {
    private final StatementService service;

    public GetStatementHistoryHandler(StatementService service) {
        this.service = service;
    }

    @Override
    public Mono<List<StatementRepository.Transition>> handle(Query<List<StatementRepository.Transition>> input) {
        GetStatementHistoryQuery operation = (GetStatementHistoryQuery) input;
        return service.history(operation.userId(), operation.reference());
    }
}
