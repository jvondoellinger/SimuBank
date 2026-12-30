package com.jvond.simubank.apis.users.application.features.confirmpasswordrecovery;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;

public record ConfirmPasswordRecoveryRequest(
    @NotBlank @Size(max = 254) String email,
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank @Pattern(regexp = "[0-9]{8}") String code,
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank @Size(min = 15, max = 128) String newPassword) {
    @Override
    public String toString() {
        return "ConfirmPasswordRecoveryRequest[redacted]";
    }
}
