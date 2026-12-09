package com.jvond.simubank.apis.users.features.dispatch;

import com.jvond.simubank.apis.users.features.getuser.GetUserHandler;
import com.jvond.simubank.apis.users.features.getuser.GetUserQuery;
import com.jvond.simubank.apis.users.features.finduserbyemail.FindUserByEmailHandler;
import com.jvond.simubank.apis.users.features.finduserbyemail.FindUserByEmailQuery;
import com.jvond.simubank.apis.users.features.checkemail.CheckEmailHandler;
import com.jvond.simubank.apis.users.features.checkemail.CheckEmailQuery;
import com.jvond.simubank.apis.users.features.listusers.ListUsersHandler;
import com.jvond.simubank.apis.users.features.listusers.ListUsersQuery;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import com.jvond.simubank.shared.exceptions.QueryExecutionException;
import reactor.core.publisher.Mono;
import org.springframework.stereotype.Component;

@Component
public final class UserQueryDispatcher {
    private final java.util.Map<Class<?>, QueryHandler<?>> handlers;
    public UserQueryDispatcher(GetUserHandler getUser, FindUserByEmailHandler findUserByEmail, CheckEmailHandler checkEmail, ListUsersHandler listUsers) {
        handlers = java.util.Map.of(GetUserQuery.class, getUser,
                FindUserByEmailQuery.class, findUserByEmail,
                CheckEmailQuery.class, checkEmail,
                ListUsersQuery.class, listUsers);
    }
    @SuppressWarnings("unchecked")
    public <T> Mono<T> handle(Query<T> message) {
        return Mono.defer(() -> {
            if (message == null || !handlers.containsKey(message.getClass())) {
                return Mono.error(new QueryExecutionException("No registered query handler."));
            }
            return ((QueryHandler<T>) handlers.get(message.getClass())).handle(message);
        });
    }
}
