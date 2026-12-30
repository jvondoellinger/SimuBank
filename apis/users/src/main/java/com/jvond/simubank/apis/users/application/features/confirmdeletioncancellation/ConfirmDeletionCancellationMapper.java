package com.jvond.simubank.apis.users.application.features.confirmdeletioncancellation;
public final class ConfirmDeletionCancellationMapper {
    private ConfirmDeletionCancellationMapper() {
    }

    public static ConfirmDeletionCancellationCommand toCommand(ConfirmDeletionCancellationRequest request) {
        return new ConfirmDeletionCancellationCommand(request.email(), request.code());
    }
}
