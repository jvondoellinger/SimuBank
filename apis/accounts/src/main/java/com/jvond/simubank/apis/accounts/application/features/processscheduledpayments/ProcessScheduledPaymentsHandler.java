package com.jvond.simubank.apis.accounts.application.features.processscheduledpayments;

import com.jvond.simubank.apis.accounts.application.ScheduledPaymentService;
import com.jvond.simubank.shared.commands.*;
import com.jvond.simubank.shared.jobs.JobQueue;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class ProcessScheduledPaymentsHandler implements CommandHandler<JobQueue.DrainResult> {
    private final ScheduledPaymentService service;

    public ProcessScheduledPaymentsHandler(ScheduledPaymentService service) {
        this.service = service;
    }

    @Override
    public Mono<JobQueue.DrainResult> handle(Command<JobQueue.DrainResult> command) {
        return service.dispatch();
    }
}
