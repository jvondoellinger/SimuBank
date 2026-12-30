package com.jvond.simubank.apis.users.application.features.blockuser;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record BlockUserRequest(
	@NotNull UUID userId
) {
}
