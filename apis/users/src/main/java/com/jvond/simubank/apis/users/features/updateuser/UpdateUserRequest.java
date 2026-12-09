package com.jvond.simubank.apis.users.features.updateuser;

import jakarta.validation.constraints.*;

public record UpdateUserRequest(@NotBlank String email, @NotBlank @Size(max=100) String displayName) { }
