package com.jvond.simubank.apis.users.application.features.requestdeletioncancellation;
import jakarta.validation.constraints.*;
public record RequestDeletionCancellationRequest(@NotBlank @Email @Size(max = 254) String email) {
    @Override
    public String toString() {
        return "RequestDeletionCancellationRequest[redacted]";
    }
}
