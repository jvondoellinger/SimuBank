package com.jvond.simubank.apis.users.application.features.checkemail;

import com.jvond.simubank.apis.users.application.features.dispatch.UserQueryDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
public final class CheckEmailEndpoint {
    private final UserQueryDispatcher queries;
    public CheckEmailEndpoint(UserQueryDispatcher queries) { this.queries = queries; }
    @GetMapping("/api/users/email-availability")
    public Mono<ResponseEntity<CheckEmailResponse>> execute(@RequestParam String email) {
        return queries.handle(CheckEmailMapper.toQuery(new CheckEmailRequest(email)))
                .map(value -> ResponseEntity.ok(CheckEmailMapper.toResponse(value)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
