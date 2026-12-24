package com.jvond.simubank.apis.users.application.features.requestverification;
import java.util.UUID;
import jakarta.validation.constraints.AssertTrue;
public record RequestVerificationRequest(UUID userId, String email) {
    @AssertTrue(message = "Provide exactly one of userId or email.")
    public boolean isIdentityValid() {
        return (userId == null) != (email == null);
    }
}
