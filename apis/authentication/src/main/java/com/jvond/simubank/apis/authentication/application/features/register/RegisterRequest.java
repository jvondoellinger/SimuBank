package com.jvond.simubank.apis.authentication.application.features.register;
import jakarta.validation.constraints.*;

public record RegisterRequest(@NotBlank @Email @Size(max=254) String email, @NotBlank @Size(max=100) String displayName, @NotBlank @Size(max=1024) String password) {
    @Override public String toString() { return "RegisterRequest[redacted]"; }
}
