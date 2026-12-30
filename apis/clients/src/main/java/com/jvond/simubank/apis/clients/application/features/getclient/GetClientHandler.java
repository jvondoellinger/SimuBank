package com.jvond.simubank.apis.clients.application.features.getclient;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.clients.domain.aggregates.Client;
import com.jvond.simubank.apis.clients.application.ClientService;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;

@Component
public final class GetClientHandler implements QueryHandler<Client> {
    private final ClientService service;

    public GetClientHandler(ClientService service) {
        this.service = service;
    }

    @Override
    public Mono<Client> handle(Query<Client> input) {
        GetClientQuery operation = (GetClientQuery) input;
        return service.get(operation.userId());
    }
}
