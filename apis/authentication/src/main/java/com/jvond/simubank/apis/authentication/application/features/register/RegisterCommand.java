package com.jvond.simubank.apis.authentication.application.features.register;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.shared.commands.Command;

public record RegisterCommand(String email, String displayName, String password) implements Command<AuthenticationService.Registration> {
    @Override public String toString() { return "RegisterCommand[redacted]"; }
}
