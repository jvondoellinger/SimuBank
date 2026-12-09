package com.jvond.simubank.apis.users.features.changeuserstatus;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.features.models.UserDetails;
import java.util.UUID;

public final class ChangeUserStatusMapper {
    private ChangeUserStatusMapper() { }
    public static ChangeUserStatusCommand toCommand(UUID userId, ChangeUserStatusRequest request) { return new ChangeUserStatusCommand(userId, request.action()); }
    public static ChangeUserStatusResponse toResponse(User user) { return new ChangeUserStatusResponse(UserDetails.from(user)); }
}
