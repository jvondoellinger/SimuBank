package com.jvond.simubank.apis.payments.application.features.getdevelopersupport;

import reactor.core.publisher.Mono;
import java.net.URI;
import com.jvond.simubank.apis.payments.application.DeveloperSupportService;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;

@Component
public final class GetDeveloperSupportHandler implements QueryHandler<URI> {
    private final DeveloperSupportService service;

    public GetDeveloperSupportHandler(DeveloperSupportService service) {
        this.service = service;
    }

    @Override
    public Mono<URI> handle(Query<URI> input) {
        GetDeveloperSupportQuery operation = (GetDeveloperSupportQuery) input;
        return service.link();
    }
}
