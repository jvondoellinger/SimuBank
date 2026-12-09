package com.jvond.simubank.apis.users.application.features.updateuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.application.models.UserDetails;
import java.util.UUID;

public final class UpdateUserMapper {
    private UpdateUserMapper() { }
    public static UpdateUserCommand toCommand(UUID userId, UpdateUserRequest request) { return new UpdateUserCommand(userId, request.email(), request.displayName()); }
    public static UpdateUserResponse toResponse(User user) { return new UpdateUserResponse(UserDetails.from(user)); }
}
