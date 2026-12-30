package com.jvond.simubank.apis.users.application.features.finduserbyemail;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class FindUserByEmailHandler implements QueryHandler<User> {
    private final UserRepository users;

    public FindUserByEmailHandler(UserRepository users) {
        this.users = users;
    }

    public Mono<User> handle(Query<User> input) {
        return Mono.defer(() -> {
            FindUserByEmailQuery query = (FindUserByEmailQuery) input;
            return users.findByEmail(new Email(query.email()));
        });
    }
}
