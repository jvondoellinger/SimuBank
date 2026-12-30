package com.jvond.simubank.apis.users.application.features.getuserspage;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import com.jvond.simubank.shared.pagination.Pagination;

@Component
public final class GetUsersPageHandler implements QueryHandler<Pagination<User>> {
    private final UserRepository users;

    public GetUsersPageHandler(UserRepository users) {
        this.users = users;
    }

    public Mono<Pagination<User>> handle(Query<Pagination<User>> input) {
        return Mono.defer(() -> {
            var query = (GetUsersPageQuery) input;
            if (query.page() < 0 || query.size() < 1 || query.size() > 100) {
                return Mono.error(
                    new InvalidUserDataException("Page must be nonnegative and size must be between 1 and 100."));
            }
            return users.findPage(query.status(), query.page(), query.size())
                .collectList()
                .map(items -> new Pagination<>(items, query.page(), query.size()));
        });
    }
}
