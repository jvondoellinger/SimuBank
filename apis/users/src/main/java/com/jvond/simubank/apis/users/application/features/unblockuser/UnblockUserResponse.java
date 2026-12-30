package com.jvond.simubank.apis.users.application.features.unblockuser;

import com.jvond.simubank.apis.users.application.models.UserDetails;

public record UnblockUserResponse(
	UserDetails user
) {
}
