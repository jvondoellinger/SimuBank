package com.jvond.simubank.apis.users.application.features.deactivateuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.application.models.UserDetails;

public final class DeactivateUserMapper {
    private DeactivateUserMapper() {
    }

    public static DeactivateUserCommand toCommand(DeactivateUserRequest request) {
        return new DeactivateUserCommand(request.userId());
    }

    public static DeactivateUserResponse toResponse(User user) {
        return new DeactivateUserResponse(UserDetails.from(user));
    }
}
