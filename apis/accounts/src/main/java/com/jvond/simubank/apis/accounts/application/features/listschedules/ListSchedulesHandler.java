package com.jvond.simubank.apis.accounts.application.features.listschedules;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import java.util.List;
import com.jvond.simubank.apis.accounts.application.ScheduledPaymentService;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;

@Component
public final class ListSchedulesHandler implements QueryHandler<List<ScheduledPayment>> {
    private final ScheduledPaymentService service;

    public ListSchedulesHandler(ScheduledPaymentService service) {
        this.service = service;
    }

    @Override
    public Mono<List<ScheduledPayment>> handle(Query<List<ScheduledPayment>> input) {
        ListSchedulesQuery operation = (ListSchedulesQuery) input;
        return service.list(operation.userId(), operation.page(), operation.size());
    }
}
