package com.jvond.simubank.apis.payments.application.features.createpix;

import com.jvond.simubank.apis.payments.application.PaymentService;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import java.util.UUID;
import com.jvond.simubank.shared.accounts.RecipientDirectory;
import reactor.core.publisher.Mono;

@Component
public final class CreatePixHandler implements CommandHandler<Payment> {
	private final PaymentService service;
	private final RecipientDirectory recipients;

	public CreatePixHandler(PaymentService service, RecipientDirectory recipients) {
		this.recipients = recipients;
		this.service = service;
	}

	@Override
	public Mono<Payment> handle(Command<Payment> input) {
		CreatePixCommand operation = (CreatePixCommand) input;

		if (operation.recipient() == null) {
			return execute(operation, operation.destinationAccount());
		}

		if (operation.destinationAccount() != null) {
			return Mono.error(new IllegalArgumentException("INVALID_RECIPIENT"));
		}

		return recipients.resolve(operation.userId(), operation.recipient())
			.flatMap(destination -> execute(operation, destination));
	}

	private Mono<Payment> execute(CreatePixCommand operation, UUID destination) {
		return service.createPix(
			operation.userId(),
			operation.idempotencyKey(),
			destination,
			operation.amount(),
			operation.description()
		);
	}
}
