package com.jvond.simubank.apis.statements.application.dispatch;
import com.jvond.simubank.shared.observability.OperationTelemetry;

import com.jvond.simubank.apis.statements.application.features.liststatements.ListStatementsQuery;
import com.jvond.simubank.apis.statements.application.features.liststatements.ListStatementsHandler;
import com.jvond.simubank.apis.statements.application.features.getstatementhistory.GetStatementHistoryQuery;
import com.jvond.simubank.apis.statements.application.features.getstatementhistory.GetStatementHistoryHandler;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import com.jvond.simubank.shared.exceptions.QueryExecutionException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.Map;

@Component
public final class StatementsQueryDispatcher {
    private final Map<Class<?>, QueryHandler<?>> handlers;
    public StatementsQueryDispatcher(ListStatementsHandler handler0,
            GetStatementHistoryHandler handler1) {
        handlers = Map.ofEntries(Map.entry(ListStatementsQuery.class, handler0),
                Map.entry(GetStatementHistoryQuery.class, handler1));
    }
    @SuppressWarnings("unchecked")
    public <T> Mono<T> handle(Query<T> message) {
        return Mono.defer(() -> {
            if (message == null || !handlers.containsKey(message.getClass())) {
                return Mono.error(new QueryExecutionException("No registered query handler."));
            }
            return OperationTelemetry.measure("statements",
                    message.getClass().getSimpleName(), () -> ((QueryHandler<T>) handlers.get(message.getClass())).handle(message));
        });
    }
}
