package com.jvond.simubank.apis.users.application.features.blockuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.application.models.UserDetails;

public final class BlockUserMapper {
    private BlockUserMapper() {
    }

    public static BlockUserCommand toCommand(BlockUserRequest request) {
        return new BlockUserCommand(request.userId());
    }

    public static BlockUserResponse toResponse(User user) {
        return new BlockUserResponse(UserDetails.from(user));
    }
}
