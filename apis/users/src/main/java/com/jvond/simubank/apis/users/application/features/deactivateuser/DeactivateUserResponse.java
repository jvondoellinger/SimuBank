package com.jvond.simubank.apis.users.application.features.deactivateuser;

import com.jvond.simubank.apis.users.application.models.UserDetails;

public record DeactivateUserResponse(
	UserDetails user
) {
}
