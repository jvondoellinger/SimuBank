package com.jvond.simubank.apis.users.application.features.finduserbyemail;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.shared.queries.Query;

public record FindUserByEmailQuery(
	String email
) implements Query<User> {
}
