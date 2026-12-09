package com.jvond.simubank.apis.users.application.features.dispatch;

import com.jvond.simubank.apis.users.application.features.getuser.GetUserHandler;
import com.jvond.simubank.apis.users.application.features.getuser.GetUserQuery;
import com.jvond.simubank.apis.users.application.features.finduserbyemail.FindUserByEmailHandler;
import com.jvond.simubank.apis.users.application.features.finduserbyemail.FindUserByEmailQuery;
import com.jvond.simubank.apis.users.application.features.checkemail.CheckEmailHandler;
import com.jvond.simubank.apis.users.application.features.checkemail.CheckEmailQuery;
import com.jvond.simubank.apis.users.application.features.listusers.ListUsersHandler;
import com.jvond.simubank.apis.users.application.features.listusers.ListUsersQuery;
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
