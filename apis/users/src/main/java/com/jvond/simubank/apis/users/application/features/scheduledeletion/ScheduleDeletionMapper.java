package com.jvond.simubank.apis.users.application.features.scheduledeletion;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.application.models.UserDetails;

public final class ScheduleDeletionMapper {
    private ScheduleDeletionMapper() {
    }

    public static ScheduleDeletionCommand toCommand(ScheduleDeletionRequest request) {
        return new ScheduleDeletionCommand(request.userId());
    }

    public static ScheduleDeletionResponse toResponse(User user) {
        return new ScheduleDeletionResponse(UserDetails.from(user));
    }
}
