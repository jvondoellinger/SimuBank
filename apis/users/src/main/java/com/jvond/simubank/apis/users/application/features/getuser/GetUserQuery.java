package com.jvond.simubank.apis.users.application.features.getuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.shared.queries.Query;
import java.util.UUID;

public record GetUserQuery(
	UUID userId
) implements Query<User> {
}
