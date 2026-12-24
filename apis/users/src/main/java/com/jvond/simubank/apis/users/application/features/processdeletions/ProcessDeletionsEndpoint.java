package com.jvond.simubank.apis.users.application.features.processdeletions;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@RestController
public final class ProcessDeletionsEndpoint {
    private final UserCommandDispatcher commands;
    private final QStashDeletionWebhookVerifier verifier;
    private final ObjectMapper json;

    public ProcessDeletionsEndpoint(UserCommandDispatcher commands, QStashDeletionWebhookVerifier verifier,
                                    ObjectMapper json) {
        this.commands = commands;
        this.verifier = verifier;
        this.json = json;
    }

    @PostMapping("/internal/users/deletions/process")
    public Mono<ResponseEntity<ProcessDeletionsResponse>> execute(
            @RequestHeader(value = "Upstash-Signature", required = false) String signature,
            @RequestBody(required = false) Mono<byte[]> request) {
        return request.defaultIfEmpty(new byte[0])
                .map(body -> authenticatedRequest(signature, body))
                .map(ProcessDeletionsMapper::toCommand)
                .flatMap(commands::handle)
                .map(result -> ResponseEntity.status(result.failed() == 0 && !result.batchLimitReached() ? 200 : 503)
                        .body(ProcessDeletionsMapper.toResponse(result)));
    }

    private ProcessDeletionsRequest authenticatedRequest(String signature, byte[] body) {
        if (!verifier.verify(signature, body)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        if (body.length == 0) {
            return new ProcessDeletionsRequest(100);
        }
        try {
            ProcessDeletionsRequest request = json.readValue(body, ProcessDeletionsRequest.class);
            if (request == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            }
            return request;
        } catch (JacksonException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
