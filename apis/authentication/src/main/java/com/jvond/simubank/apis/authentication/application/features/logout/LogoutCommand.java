package com.jvond.simubank.apis.authentication.application.features.logout;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.shared.commands.Command;

public record LogoutCommand(String accessToken, String refreshToken) implements Command<Void> {
    @Override public String toString() { return "LogoutCommand[redacted]"; }
}
