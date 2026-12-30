package com.jvond.simubank.apis.payments.application.features.cancelpix;

import com.jvond.simubank.apis.payments.application.PaymentService;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class CancelPixHandler implements CommandHandler<Payment> {
	private final PaymentService service;

	public CancelPixHandler(PaymentService service) {
		this.service = service;
	}

	@Override
	public Mono<Payment> handle(Command<Payment> input) {
		CancelPixCommand operation = (CancelPixCommand) input;

		return service.cancelPix(operation.userId(), operation.id());
	}
}
