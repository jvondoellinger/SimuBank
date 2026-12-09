package com.jvond.simubank.apis.users.application.features.canceldeletion;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.application.models.UserDetails;

public final class CancelDeletionMapper {
    private CancelDeletionMapper() { }
    public static CancelDeletionCommand toCommand(CancelDeletionRequest request) { return new CancelDeletionCommand(request.userId()); }
    public static CancelDeletionResponse toResponse(User user) { return new CancelDeletionResponse(UserDetails.from(user)); }
}
