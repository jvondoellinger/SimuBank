package com.jvond.simubank.apis.authentication.application.dispatch;

import com.jvond.simubank.shared.observability.OperationTelemetry;
import com.jvond.simubank.apis.authentication.application.features.listsessions.*;
import com.jvond.simubank.apis.authentication.application.features.listusersessions.*;
import com.jvond.simubank.shared.queries.*;
import com.jvond.simubank.shared.exceptions.QueryExecutionException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.Map;

@Component
public final class AuthenticationQueryDispatcher {
    private final Map<Class<?>, QueryHandler<?>> handlers;
    public AuthenticationQueryDispatcher(ListSessionsHandler listsessions, ListUserSessionsHandler adminHandler) {
        handlers = Map.ofEntries(Map.entry(ListUserSessionsQuery.class, adminHandler),
                Map.entry(ListSessionsQuery.class, listsessions));
    }
    @SuppressWarnings("unchecked")
    public <T> Mono<T> handle(Query<T> operation) {
        return Mono.defer(() -> {
            if (operation == null || !handlers.containsKey(operation.getClass()))
                return Mono.error(new QueryExecutionException("No registered authentication handler."));
            return OperationTelemetry.measure("authentication",
                    operation.getClass().getSimpleName(), () -> ((QueryHandler<T>) handlers.get(operation.getClass())).handle(operation));
        });
    }
}
