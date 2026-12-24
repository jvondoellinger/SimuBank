package com.jvond.simubank.apis.clients.application.dispatch;
import com.jvond.simubank.shared.observability.OperationTelemetry;

import com.jvond.simubank.apis.clients.application.features.getclient.GetClientQuery;
import com.jvond.simubank.apis.clients.application.features.getclient.GetClientHandler;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import com.jvond.simubank.shared.exceptions.QueryExecutionException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.Map;

@Component
public final class ClientsQueryDispatcher {
    private final Map<Class<?>, QueryHandler<?>> handlers;
    public ClientsQueryDispatcher(GetClientHandler handler0) {
        handlers = Map.ofEntries(Map.entry(GetClientQuery.class, handler0));
    }
    @SuppressWarnings("unchecked")
    public <T> Mono<T> handle(Query<T> message) {
        return Mono.defer(() -> {
            if (message == null || !handlers.containsKey(message.getClass())) {
                return Mono.error(new QueryExecutionException("No registered query handler."));
            }
            return OperationTelemetry.measure("clients",
                    message.getClass().getSimpleName(), () -> ((QueryHandler<T>) handlers.get(message.getClass())).handle(message));
        });
    }
}
