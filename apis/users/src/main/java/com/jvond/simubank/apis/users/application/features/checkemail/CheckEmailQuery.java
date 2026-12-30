package com.jvond.simubank.apis.users.application.features.checkemail;

import com.jvond.simubank.shared.queries.Query;

public record CheckEmailQuery(
	String email
) implements Query<Boolean> {
}
