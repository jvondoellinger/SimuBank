package com.jvond.simubank.apis.statements.application.features.liststatements;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.statements.application.StatementService;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;

@Component
public final class ListStatementsHandler implements QueryHandler<StatementService.Page> {
    private final StatementService service;

    public ListStatementsHandler(StatementService service) {
        this.service = service;
    }

    @Override
    public Mono<StatementService.Page> handle(Query<StatementService.Page> input) {
        ListStatementsQuery operation = (ListStatementsQuery) input;
        return service.list(operation.userId(), operation.page(), operation.size());
    }
}
