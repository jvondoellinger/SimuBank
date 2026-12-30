package com.jvond.simubank.apis.clients.application.features.confirmclientchange;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.clients.application.ClientChangeService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;

@Component
public final class ConfirmClientChangeHandler implements CommandHandler<Void> {
    private final ClientChangeService service;

    public ConfirmClientChangeHandler(ClientChangeService service) {
        this.service = service;
    }

    @Override
    public Mono<Void> handle(Command<Void> input) {
        ConfirmClientChangeCommand operation = (ConfirmClientChangeCommand) input;
        return service.confirm(operation.userId(), operation.requestId(), operation.code());
    }
}
