package com.jvond.simubank.apis.users.application.features.getuserspage;

import com.jvond.simubank.apis.users.application.dispatch.UserQueryDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;

@RestController
public final class GetUsersPageEndpoint {
    private final UserQueryDispatcher queries;
    public GetUsersPageEndpoint(UserQueryDispatcher queries) { this.queries = queries; }
    @GetMapping("/api/users")
    public Mono<GetUsersPageResponse> execute(@RequestParam(required=false) UserStatus status,
                                           @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return queries.handle(GetUsersPageMapper.toQuery(new GetUsersPageRequest(status, page, size)))
                .map(GetUsersPageMapper::toResponse);
    }
}
