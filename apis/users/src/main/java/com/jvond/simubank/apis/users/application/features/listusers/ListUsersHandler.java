package com.jvond.simubank.apis.users.application.features.listusers;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.List;

@Component
public final class ListUsersHandler implements QueryHandler<List<User>> {
    private final UserRepository users;
    public ListUsersHandler(UserRepository users) { this.users = users; }
    public Mono<List<User>> handle(Query<List<User>> input) {
        return Mono.defer(() -> {
            var query = (ListUsersQuery) input;
            if (query.page() < 0 || query.size() < 1 || query.size() > 100) {
                return Mono.error(new InvalidUserDataException("Page must be nonnegative and size must be between 1 and 100."));
            }
            return users.findPage(query.status(), query.page(), query.size()).collectList();
        });
    }
}
