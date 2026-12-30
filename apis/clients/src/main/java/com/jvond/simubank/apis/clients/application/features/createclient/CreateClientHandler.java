package com.jvond.simubank.apis.clients.application.features.createclient;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.clients.domain.aggregates.Client;
import com.jvond.simubank.apis.clients.application.ClientService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;

@Component
public final class CreateClientHandler implements CommandHandler<Client> {
    private final ClientService service;

    public CreateClientHandler(ClientService service) {
        this.service = service;
    }

    @Override
    public Mono<Client> handle(Command<Client> input) {
        CreateClientCommand operation = (CreateClientCommand) input;
        return service.create(operation.userId(), operation.cpf(), operation.fullName(), operation.birthDate(),
            operation.address());
    }
}
