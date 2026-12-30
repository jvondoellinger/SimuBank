package com.jvond.simubank.apis.clients.application.features.requestclientchange;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.clients.application.ClientChangeService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;

@Component
public final class RequestClientChangeHandler implements CommandHandler<UUID> {
    private final ClientChangeService service;

    public RequestClientChangeHandler(ClientChangeService service) {
        this.service = service;
    }

    @Override
    public Mono<UUID> handle(Command<UUID> input) {
        RequestClientChangeCommand operation = (RequestClientChangeCommand) input;
        return service.request(operation.userId(), operation.proposed());
    }
}
