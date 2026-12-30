package com.jvond.simubank.apis.users.application.features.requestdeletioncancellation;
public final class RequestDeletionCancellationMapper {
    private RequestDeletionCancellationMapper() {
    }

    public static RequestDeletionCancellationCommand toCommand(RequestDeletionCancellationRequest request) {
        return new RequestDeletionCancellationCommand(request.email());
    }
}
