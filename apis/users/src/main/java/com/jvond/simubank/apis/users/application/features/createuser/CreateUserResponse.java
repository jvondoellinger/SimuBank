package com.jvond.simubank.apis.users.application.features.createuser;

import com.jvond.simubank.apis.users.application.models.UserDetails;

public record CreateUserResponse(
	UserDetails user
) {
}
