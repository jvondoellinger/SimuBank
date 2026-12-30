package com.jvond.simubank.apis.users.application.features.registeruser;

import java.util.UUID;

public record RegisterUserResponse(
	UUID userId,
	String status,
	boolean verificationRequested
) {
}
