package com.jvond.simubank.apis.users.application.features.processdeletions;
import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
@RestController
public final class ProcessDeletionsEndpoint {
    private final UserCommandDispatcher commands;
    public ProcessDeletionsEndpoint(UserCommandDispatcher commands) { this.commands = commands; }

    @PostMapping("/internal/users/deletions/process")
    public Mono<ResponseEntity<ProcessDeletionsResponse>> execute(@Valid @RequestBody(required=false) Mono<ProcessDeletionsRequest> request) {
        return request.defaultIfEmpty(new ProcessDeletionsRequest(100))
                .map(ProcessDeletionsMapper::toCommand)
                .flatMap(commands::handle)
                .map(result ->
                        ResponseEntity
                                .status(result.failed() == 0 ? 200 : 503)
                                .body(ProcessDeletionsMapper.toResponse(result)));
    }
}
