package com.jvond.simubank.apis.accounts.application.features.transfer;

import java.util.UUID;
import com.jvond.simubank.shared.accounts.RecipientDirectory;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.accounts.application.AccountService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;

@Component
public final class TransferHandler implements CommandHandler<UUID> {
	private final AccountService service;
	private final RecipientDirectory recipients;

	public TransferHandler(AccountService service, RecipientDirectory recipients) {
		this.recipients = recipients;
		this.service = service;
	}

	@Override
	public Mono<UUID> handle(Command<UUID> input) {
		TransferCommand operation = (TransferCommand) input;

		if (operation.recipient() == null) {
			return execute(operation, operation.destinationAccount());
		}

		if (operation.destinationAccount() != null) {
			return Mono.error(new IllegalArgumentException("INVALID_RECIPIENT"));
		}

		return recipients.resolve(operation.userId(), operation.recipient())
			.flatMap(destination -> execute(operation, destination));
	}

	private Mono<UUID> execute(TransferCommand operation, UUID destination) {
		return service.transfer(
			operation.userId(),
			destination,
			operation.reference(),
			operation.amount()
		);
	}
}
