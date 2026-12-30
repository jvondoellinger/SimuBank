package com.jvond.simubank.apis.users.application.features.verifyemail;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record VerifyEmailForm(
	@NotNull UUID userId,
	@NotBlank @Pattern(regexp = "[0-9]{8}") String code
) {
}
