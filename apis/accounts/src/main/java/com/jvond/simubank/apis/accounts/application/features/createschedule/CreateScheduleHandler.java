package com.jvond.simubank.apis.accounts.application.features.createschedule;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import com.jvond.simubank.apis.accounts.application.ScheduledPaymentService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;

@Component
public final class CreateScheduleHandler implements CommandHandler<ScheduledPayment> {
    private final ScheduledPaymentService service;

    public CreateScheduleHandler(ScheduledPaymentService service) {
        this.service = service;
    }

    @Override
    public Mono<ScheduledPayment> handle(Command<ScheduledPayment> input) {
        CreateScheduleCommand operation = (CreateScheduleCommand) input;
        return service.create(operation.userId(), operation.idempotencyKey(), operation.method(),
            operation.destinationAccount(), operation.amount(), operation.description(), operation.dueAt());
    }
}
