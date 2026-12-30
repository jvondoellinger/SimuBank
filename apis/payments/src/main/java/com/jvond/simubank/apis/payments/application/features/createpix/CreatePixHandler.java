package com.jvond.simubank.apis.payments.application.features.createpix;

import com.jvond.simubank.apis.payments.application.PaymentService;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class CreatePixHandler implements CommandHandler<Payment> {
	private final PaymentService service;

	public CreatePixHandler(PaymentService service) {
		this.service = service;
	}

	@Override
	public Mono<Payment> handle(Command<Payment> input) {
		CreatePixCommand operation = (CreatePixCommand) input;

		return service.createPix(
			operation.userId(),
			operation.idempotencyKey(),
			operation.destinationAccount(),
			operation.amount(),
			operation.description()
		);
	}
}
