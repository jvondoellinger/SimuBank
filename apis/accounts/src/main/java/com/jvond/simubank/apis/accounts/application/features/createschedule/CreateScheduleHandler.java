package com.jvond.simubank.apis.accounts.application.features.createschedule;

import java.util.UUID;
import com.jvond.simubank.shared.accounts.RecipientDirectory;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import com.jvond.simubank.apis.accounts.application.ScheduledPaymentService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;

@Component
public final class CreateScheduleHandler implements CommandHandler<ScheduledPayment> {
	private final ScheduledPaymentService service;
	private final RecipientDirectory recipients;

	public CreateScheduleHandler(ScheduledPaymentService service, RecipientDirectory recipients) {
		this.recipients = recipients;
		this.service = service;
	}

	@Override
	public Mono<ScheduledPayment> handle(Command<ScheduledPayment> input) {
		CreateScheduleCommand operation = (CreateScheduleCommand) input;

		if (operation.recipient() == null) {
			return execute(operation, operation.destinationAccount());
		}

		if (operation.destinationAccount() != null) {
			return Mono.error(new IllegalArgumentException("INVALID_RECIPIENT"));
		}

		return recipients.resolve(operation.userId(), operation.recipient())
			.flatMap(destination -> execute(operation, destination));
	}

	private Mono<ScheduledPayment> execute(CreateScheduleCommand operation, UUID destination) {
		return service.create(
			operation.userId(),
			operation.idempotencyKey(),
			operation.method(),
			destination,
			operation.amount(),
			operation.description(),
			operation.dueAt()
		);
	}
}
