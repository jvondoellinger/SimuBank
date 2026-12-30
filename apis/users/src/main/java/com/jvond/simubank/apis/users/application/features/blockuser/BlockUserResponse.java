package com.jvond.simubank.apis.users.application.features.blockuser;

import com.jvond.simubank.apis.users.application.models.UserDetails;

public record BlockUserResponse(
	UserDetails user
) {
}
