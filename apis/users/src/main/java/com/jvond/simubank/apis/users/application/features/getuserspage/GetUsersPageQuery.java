package com.jvond.simubank.apis.users.application.features.getuserspage;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.shared.pagination.Pagination;

public record GetUsersPageQuery(
	UserStatus status,
	int page,
	int size
) implements Query<Pagination<User>> {
}
