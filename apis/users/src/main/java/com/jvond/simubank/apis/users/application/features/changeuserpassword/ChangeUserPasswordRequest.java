package com.jvond.simubank.apis.users.application.features.changeuserpassword;
import jakarta.validation.constraints.*;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonProperty;
public record ChangeUserPasswordRequest(
    @NotNull UUID userId,
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotNull @Size(max = 128) String currentPassword,
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank @Size(min = 15, max = 128) String newPassword) {
    @Override
    public String toString() {
        return "ChangeUserPasswordRequest[redacted]";
    }
}
