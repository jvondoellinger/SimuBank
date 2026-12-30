package com.jvond.simubank.apis.users.application.features.unblockuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.application.models.UserDetails;

public final class UnblockUserMapper {
    private UnblockUserMapper() {
    }

    public static UnblockUserCommand toCommand(UnblockUserRequest request) {
        return new UnblockUserCommand(request.userId());
    }

    public static UnblockUserResponse toResponse(User user) {
        return new UnblockUserResponse(UserDetails.from(user));
    }
}
