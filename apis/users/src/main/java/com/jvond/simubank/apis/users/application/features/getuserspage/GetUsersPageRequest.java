package com.jvond.simubank.apis.users.application.features.getuserspage;

import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;

public record GetUsersPageRequest(
	UserStatus status,
	int page,
	int size
) {
}
