package com.jvond.simubank.apis.users.application.features.scheduledeletion;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record ScheduleDeletionRequest(
	@NotNull UUID userId
) {
}
