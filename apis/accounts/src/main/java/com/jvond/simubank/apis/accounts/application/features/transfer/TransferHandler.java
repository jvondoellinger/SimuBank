package com.jvond.simubank.apis.accounts.application.features.transfer;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.accounts.application.AccountService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;

@Component
public final class TransferHandler implements CommandHandler<UUID> {
    private final AccountService service;

    public TransferHandler(AccountService service) {
        this.service = service;
    }

    @Override
    public Mono<UUID> handle(Command<UUID> input) {
        TransferCommand operation = (TransferCommand) input;
        return service.transfer(operation.userId(), operation.destinationAccount(), operation.reference(),
            operation.amount());
    }
}
