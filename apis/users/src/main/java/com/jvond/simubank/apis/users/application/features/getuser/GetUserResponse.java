package com.jvond.simubank.apis.users.application.features.getuser;

import com.jvond.simubank.apis.users.application.models.UserDetails;

public record GetUserResponse(
	UserDetails user
) {
}
