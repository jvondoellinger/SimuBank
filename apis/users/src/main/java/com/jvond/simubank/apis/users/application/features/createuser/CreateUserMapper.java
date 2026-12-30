package com.jvond.simubank.apis.users.application.features.createuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.application.models.UserDetails;

public final class CreateUserMapper {
    private CreateUserMapper() {
    }

    public static CreateUserCommand toCommand(CreateUserRequest request) {
        return new CreateUserCommand(request.email(), request.displayName(), request.password());
    }

    public static CreateUserResponse toResponse(User user) {
        return new CreateUserResponse(UserDetails.from(user));
    }
}
