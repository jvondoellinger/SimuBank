package com.jvond.simubank.apis.users.application.features.listusers;

import com.jvond.simubank.apis.users.application.features.dispatch.UserQueryDispatcher;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;

@RestController
public final class ListUsersEndpoint {
    private final UserQueryDispatcher queries;
    public ListUsersEndpoint(UserQueryDispatcher queries) { this.queries = queries; }
    @GetMapping("/api/users")
    public Mono<ListUsersResponse> execute(@RequestParam(required=false) UserStatus status,
                                           @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return queries.handle(ListUsersMapper.toQuery(new ListUsersRequest(status, page, size)))
                .map(users -> ListUsersMapper.toResponse(users, page, size));
    }
}
