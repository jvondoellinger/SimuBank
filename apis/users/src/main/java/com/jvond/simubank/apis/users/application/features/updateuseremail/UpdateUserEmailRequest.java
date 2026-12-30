package com.jvond.simubank.apis.users.application.features.updateuseremail;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record UpdateUserEmailRequest(
	@NotNull UUID userId,
	@NotBlank String email
) {
}
