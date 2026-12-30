package com.jvond.simubank.apis.authentication.application.features.login;
public final class LoginMapper {
    private LoginMapper() {
    }

    public static LoginCommand toCommand(LoginRequest request) {
        return new LoginCommand(request.email(), request.password());
    }
}
