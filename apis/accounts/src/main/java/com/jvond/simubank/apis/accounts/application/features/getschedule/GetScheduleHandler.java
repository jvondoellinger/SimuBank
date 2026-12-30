package com.jvond.simubank.apis.accounts.application.features.getschedule;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import com.jvond.simubank.apis.accounts.application.ScheduledPaymentService;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;

@Component
public final class GetScheduleHandler implements QueryHandler<ScheduledPayment> {
    private final ScheduledPaymentService service;

    public GetScheduleHandler(ScheduledPaymentService service) {
        this.service = service;
    }

    @Override
    public Mono<ScheduledPayment> handle(Query<ScheduledPayment> input) {
        GetScheduleQuery operation = (GetScheduleQuery) input;
        return service.get(operation.userId(), operation.id());
    }
}
