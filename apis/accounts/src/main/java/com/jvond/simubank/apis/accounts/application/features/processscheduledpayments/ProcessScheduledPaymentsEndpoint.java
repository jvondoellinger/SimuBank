package com.jvond.simubank.apis.accounts.application.features.processscheduledpayments;

import com.jvond.simubank.apis.accounts.application.dispatch.AccountsCommandDispatcher;
import com.jvond.simubank.shared.jobs.QStashSignatureVerifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

@RestController
public final class ProcessScheduledPaymentsEndpoint {
    private final AccountsCommandDispatcher commands;
    private final QStashSignatureVerifier verifier;

    public ProcessScheduledPaymentsEndpoint(
        AccountsCommandDispatcher commands,
        @Value("${banking.schedules.webhook.current-signing-key:}") String current,
        @Value("${banking.schedules.webhook.next-signing-key:}") String next,
        @Value("${banking.schedules.webhook.url:}") String destination,
        ObjectMapper json) {
        this.commands = commands;
        this.verifier = new QStashSignatureVerifier(current, next, destination, json);
    }

    @PostMapping("/internal/accounts/scheduled-payments/process")
    public Mono<ResponseEntity<ProcessScheduledPaymentsResponse>> execute(
        @RequestHeader(value = "Upstash-Signature", required = false) String signature,
        @RequestBody(required = false) Mono<byte[]> body) {
        return body.defaultIfEmpty(new byte[0]).flatMap(raw -> {
            if (!verifier.verify(signature, raw))
                return Mono.error(new ResponseStatusException(HttpStatus.UNAUTHORIZED));
            return commands.handle(new ProcessScheduledPaymentsCommand());
        })
            .map(result -> ResponseEntity.status(result.failed() == 0 && !result.morePending() ? 200 : 503)
                .body(ProcessScheduledPaymentsMapper.toResponse(result)));
    }
}
