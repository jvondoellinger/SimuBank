package com.jvond.simubank.apis.users.application.features.requestverification;

import java.time.Instant;

public record RequestVerificationResponse(
	Instant expiresAt
) {
}
