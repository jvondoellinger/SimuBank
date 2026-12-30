package com.jvond.simubank.apis.authentication.application.features.login;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.shared.commands.Command;

public record LoginCommand(String email, String password) implements Command<AuthenticationService.IssuedTokens> {
    @Override
    public String toString() {
        return "LoginCommand[redacted]";
    }
}
