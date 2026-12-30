package com.jvond.simubank.apis.users.application.features.getuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class GetUserHandler implements QueryHandler<User> {
    private final UserRepository users;

    public GetUserHandler(UserRepository users) {
        this.users = users;
    }

    public Mono<User> handle(Query<User> input) {
        return Mono.defer(() -> {
            GetUserQuery query = (GetUserQuery) input;
            return users.findById(query.userId());
        });
    }
}
