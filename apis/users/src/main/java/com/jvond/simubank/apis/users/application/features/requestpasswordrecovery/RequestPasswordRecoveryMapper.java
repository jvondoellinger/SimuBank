package com.jvond.simubank.apis.users.application.features.requestpasswordrecovery;

public final class RequestPasswordRecoveryMapper {
    private RequestPasswordRecoveryMapper() {
    }

    public static RequestPasswordRecoveryCommand toCommand(RequestPasswordRecoveryRequest request) {
        return new RequestPasswordRecoveryCommand(request.email());
    }
}
