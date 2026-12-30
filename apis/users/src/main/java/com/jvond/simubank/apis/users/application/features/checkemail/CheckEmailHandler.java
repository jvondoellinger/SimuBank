package com.jvond.simubank.apis.users.application.features.checkemail;

import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class CheckEmailHandler implements QueryHandler<Boolean> {
    private final UserRepository users;

    public CheckEmailHandler(UserRepository users) {
        this.users = users;
    }

    public Mono<Boolean> handle(Query<Boolean> input) {
        return Mono.defer(() -> {
            CheckEmailQuery query = (CheckEmailQuery) input;
            return users.existsByEmail(new Email(query.email())).map(exists -> !exists);
        });
    }
}
