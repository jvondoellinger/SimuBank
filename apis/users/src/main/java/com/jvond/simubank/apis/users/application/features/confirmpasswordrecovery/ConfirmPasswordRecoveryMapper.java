package com.jvond.simubank.apis.users.application.features.confirmpasswordrecovery;

public final class ConfirmPasswordRecoveryMapper {
    private ConfirmPasswordRecoveryMapper() {
    }

    public static ConfirmPasswordRecoveryCommand toCommand(ConfirmPasswordRecoveryRequest request) {
        return new ConfirmPasswordRecoveryCommand(request.email(), request.code(), request.newPassword());
    }
}
