package com.jvond.simubank.apis.accounts.application.features.cancelschedule;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.accounts.application.ScheduledPaymentService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;

@Component
public final class CancelScheduleHandler implements CommandHandler<Void> {
    private final ScheduledPaymentService service;

    public CancelScheduleHandler(ScheduledPaymentService service) {
        this.service = service;
    }

    @Override
    public Mono<Void> handle(Command<Void> input) {
        CancelScheduleCommand operation = (CancelScheduleCommand) input;
        return service.cancel(operation.userId(), operation.id());
    }
}
