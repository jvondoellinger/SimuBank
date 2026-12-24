package com.jvond.simubank.apis.accounts.application.dispatch;
import com.jvond.simubank.shared.observability.OperationTelemetry;

import com.jvond.simubank.apis.accounts.application.features.getaccount.GetAccountQuery;
import com.jvond.simubank.apis.accounts.application.features.getaccount.GetAccountHandler;
import com.jvond.simubank.apis.accounts.application.features.listschedules.ListSchedulesQuery;
import com.jvond.simubank.apis.accounts.application.features.listschedules.ListSchedulesHandler;
import com.jvond.simubank.apis.accounts.application.features.getschedule.GetScheduleQuery;
import com.jvond.simubank.apis.accounts.application.features.getschedule.GetScheduleHandler;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import com.jvond.simubank.shared.exceptions.QueryExecutionException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.Map;

@Component
public final class AccountsQueryDispatcher {
    private final Map<Class<?>, QueryHandler<?>> handlers;
    public AccountsQueryDispatcher(GetAccountHandler handler0,
            ListSchedulesHandler handler1,
            GetScheduleHandler handler2) {
        handlers = Map.ofEntries(Map.entry(GetAccountQuery.class, handler0),
                Map.entry(ListSchedulesQuery.class, handler1),
                Map.entry(GetScheduleQuery.class, handler2));
    }
    @SuppressWarnings("unchecked")
    public <T> Mono<T> handle(Query<T> message) {
        return Mono.defer(() -> {
            if (message == null || !handlers.containsKey(message.getClass())) {
                return Mono.error(new QueryExecutionException("No registered query handler."));
            }
            return OperationTelemetry.measure("accounts",
                    message.getClass().getSimpleName(), () -> ((QueryHandler<T>) handlers.get(message.getClass())).handle(message));
        });
    }
}
