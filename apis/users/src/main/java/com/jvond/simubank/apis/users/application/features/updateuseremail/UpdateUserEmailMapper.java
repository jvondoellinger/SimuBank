package com.jvond.simubank.apis.users.application.features.updateuseremail;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.application.models.UserDetails;
import java.util.UUID;

public final class UpdateUserEmailMapper {
    private UpdateUserEmailMapper() {
    }

    public static UpdateUserEmailCommand toCommand(UpdateUserEmailRequest request) {
        return new UpdateUserEmailCommand(request.userId(), request.email());
    }

    public static UpdateUserEmailResponse toResponse(User user) {
        return new UpdateUserEmailResponse(UserDetails.from(user));
    }
}
