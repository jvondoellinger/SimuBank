package com.jvond.simubank.apis.users.application.features.getuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.application.models.UserDetails;

public final class GetUserMapper {
    private GetUserMapper() {
    }

    public static GetUserQuery toQuery(GetUserRequest request) {
        return new GetUserQuery(request.userId());
    }

    public static GetUserResponse toResponse(User value) {
        return new GetUserResponse(UserDetails.from(value));
    }
}
