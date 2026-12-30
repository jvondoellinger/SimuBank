package com.jvond.simubank.apis.users.application.features.unblockuser;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record UnblockUserRequest(
	@NotNull UUID userId
) {
}
