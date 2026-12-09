package com.jvond.simubank.apis.users.application.features.getuser;

import com.jvond.simubank.apis.users.application.features.dispatch.UserQueryDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;

@RestController
public final class GetUserEndpoint {
    private final UserQueryDispatcher queries;
    public GetUserEndpoint(UserQueryDispatcher queries) { this.queries = queries; }
    @GetMapping("/api/users/{userId}")
    public Mono<ResponseEntity<GetUserResponse>> execute(@PathVariable UUID userId) {
        return queries.handle(GetUserMapper.toQuery(new GetUserRequest(userId)))
                .map(value -> ResponseEntity.ok(GetUserMapper.toResponse(value)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
