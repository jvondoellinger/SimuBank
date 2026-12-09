package com.jvond.simubank.apis.users.application.features.finduserbyemail;

import com.jvond.simubank.apis.users.application.features.dispatch.UserQueryDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
public final class FindUserByEmailEndpoint {
    private final UserQueryDispatcher queries;
    public FindUserByEmailEndpoint(UserQueryDispatcher queries) { this.queries = queries; }
    @GetMapping("/api/users/by-email")
    public Mono<ResponseEntity<FindUserByEmailResponse>> execute(@RequestParam String email) {
        return queries.handle(FindUserByEmailMapper.toQuery(new FindUserByEmailRequest(email)))
                .map(value -> ResponseEntity.ok(FindUserByEmailMapper.toResponse(value)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
