package com.jvond.simubank.apis.payments.application.dispatch;
import com.jvond.simubank.shared.observability.OperationTelemetry;

import com.jvond.simubank.apis.payments.application.features.getpaymentmethods.GetPaymentMethodsQuery;
import com.jvond.simubank.apis.payments.application.features.getpaymentmethods.GetPaymentMethodsHandler;
import com.jvond.simubank.apis.payments.application.features.getpayment.GetPaymentQuery;
import com.jvond.simubank.apis.payments.application.features.getpayment.GetPaymentHandler;
import com.jvond.simubank.apis.payments.application.features.getdevelopersupport.GetDeveloperSupportQuery;
import com.jvond.simubank.apis.payments.application.features.getdevelopersupport.GetDeveloperSupportHandler;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import com.jvond.simubank.shared.exceptions.QueryExecutionException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.Map;

@Component
public final class PaymentsQueryDispatcher {
    private final Map<Class<?>, QueryHandler<?>> handlers;
    public PaymentsQueryDispatcher(GetPaymentMethodsHandler handler0,
            GetPaymentHandler handler1,
            GetDeveloperSupportHandler handler2) {
        handlers = Map.ofEntries(Map.entry(GetPaymentMethodsQuery.class, handler0),
                Map.entry(GetPaymentQuery.class, handler1),
                Map.entry(GetDeveloperSupportQuery.class, handler2));
    }
    @SuppressWarnings("unchecked")
    public <T> Mono<T> handle(Query<T> message) {
        return Mono.defer(() -> {
            if (message == null || !handlers.containsKey(message.getClass())) {
                return Mono.error(new QueryExecutionException("No registered query handler."));
            }
            return OperationTelemetry.measure("payments",
                    message.getClass().getSimpleName(), () -> ((QueryHandler<T>) handlers.get(message.getClass())).handle(message));
        });
    }
}
