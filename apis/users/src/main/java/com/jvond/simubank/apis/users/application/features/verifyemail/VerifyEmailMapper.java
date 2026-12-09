package com.jvond.simubank.apis.users.application.features.verifyemail;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.application.models.UserDetails;
import java.util.UUID;
public final class VerifyEmailMapper {
    private VerifyEmailMapper() { }
    public static VerifyEmailCommand toCommand(VerifyEmailRequest request) { return new VerifyEmailCommand(request.userId(), request.code()); }
    public static VerifyEmailResponse toResponse(User user) { return new VerifyEmailResponse(UserDetails.from(user)); }
}
