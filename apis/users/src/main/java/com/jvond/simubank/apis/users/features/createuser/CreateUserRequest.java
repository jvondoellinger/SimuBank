package com.jvond.simubank.apis.users.features.createuser;

import jakarta.validation.constraints.*;

public record CreateUserRequest(@NotBlank String email, @NotBlank @Size(max=100) String displayName) { }
