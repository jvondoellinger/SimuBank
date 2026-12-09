package com.jvond.simubank.apis.users.application.features.listusers;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import java.util.List;

public record ListUsersQuery(UserStatus status, int page, int size) implements Query<List<User>> { }
