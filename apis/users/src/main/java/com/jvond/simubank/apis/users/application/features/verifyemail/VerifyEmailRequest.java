package com.jvond.simubank.apis.users.application.features.verifyemail;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.AssertTrue;
import java.util.UUID;
import jakarta.validation.constraints.Pattern;
public record VerifyEmailRequest(UUID userId, String email, @NotBlank @Pattern(regexp = "[0-9]{8}") String code) {
    @AssertTrue(message = "Provide exactly one of userId or email.")
    public boolean isIdentityValid() {
        return (userId == null) != (email == null);
    }
}
