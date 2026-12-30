package com.jvond.simubank.apis.users.application.features.getuser;

import java.util.UUID;

public record GetUserRequest(
	UUID userId
) {
}
