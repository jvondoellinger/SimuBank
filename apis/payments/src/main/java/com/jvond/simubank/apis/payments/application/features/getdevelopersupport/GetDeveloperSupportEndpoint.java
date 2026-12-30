package com.jvond.simubank.apis.payments.application.features.getdevelopersupport;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.payments.application.dispatch.PaymentsQueryDispatcher;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public final class GetDeveloperSupportEndpoint {
    private final PaymentsQueryDispatcher dispatcher;

    public GetDeveloperSupportEndpoint(PaymentsQueryDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @GetMapping("/api/support/developer")
    public Mono<ResponseEntity<GetDeveloperSupportResponse>> execute() {
        return dispatcher.handle(GetDeveloperSupportMapper.toQuery())
            .map(value -> ResponseEntity.ok(GetDeveloperSupportMapper.toResponse(value)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
