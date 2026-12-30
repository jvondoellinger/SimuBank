package com.jvond.simubank.apis.users.application.features.getuser;

import com.jvond.simubank.apis.users.application.dispatch.UserQueryDispatcher;
import com.jvond.simubank.apis.users.application.services.UserAuthorization;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.UUID;

@RestController
public final class GetUserEndpoint {
    private final UserQueryDispatcher queries;
    private final UserAuthorization authorization;

    public GetUserEndpoint(UserQueryDispatcher queries, UserAuthorization authorization) {
        this.queries = queries;
        this.authorization = authorization;
    }

    @GetMapping("/api/users/by-id")
    public Mono<ResponseEntity<GetUserResponse>> execute(@RequestParam(name = "id") UUID userId) {
        return authorization.requireOwner(userId)
            .then(queries.handle(GetUserMapper.toQuery(new GetUserRequest(userId))))
            .map(value -> ResponseEntity.ok(GetUserMapper.toResponse(value)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
