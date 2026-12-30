package com.jvond.simubank.apis.users.application.features.createuser;

import jakarta.validation.constraints.*;
import com.fasterxml.jackson.annotation.JsonProperty;

public record CreateUserRequest(
    @NotBlank String email,
    @NotBlank @Size(max = 100) String displayName,
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank @Size(min = 15, max = 128) String password) {
    @Override
    public String toString() {
        return "CreateUserRequest[redacted]";
    }
}
