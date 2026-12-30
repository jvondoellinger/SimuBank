package com.jvond.simubank.apis.users.application.features.requestpasswordrecovery;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RequestPasswordRecoveryRequest(@NotBlank @Size(max = 254) String email) {
    @Override
    public String toString() {
        return "RequestPasswordRecoveryRequest[redacted]";
    }
}
