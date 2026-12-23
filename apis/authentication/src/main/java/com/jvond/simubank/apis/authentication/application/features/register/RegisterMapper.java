package com.jvond.simubank.apis.authentication.application.features.register;
public final class RegisterMapper {
    private RegisterMapper() {}
    public static RegisterResponse toResponse(com.jvond.simubank.apis.authentication.application.services.AuthenticationService.Registration result) {
        return new RegisterResponse(result.userId(), result.status(), result.verificationRequested());
    }
    public static RegisterCommand toCommand(RegisterRequest request) {
        return new RegisterCommand(request.email(), request.displayName(), request.password());
    }
}
