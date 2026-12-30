package com.jvond.simubank.apis.users.application.features.confirmdeletioncancellation;
import jakarta.validation.constraints.*;
public record ConfirmDeletionCancellationRequest(
    @NotBlank @Email @Size(max = 254) String email,
    @NotBlank @Pattern(regexp = "[0-9]{8}") String code) {
    @Override
    public String toString() {
        return "ConfirmDeletionCancellationRequest[redacted]";
    }
}
