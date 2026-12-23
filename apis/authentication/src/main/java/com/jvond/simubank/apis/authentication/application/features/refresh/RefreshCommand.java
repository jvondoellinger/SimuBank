package com.jvond.simubank.apis.authentication.application.features.refresh;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.shared.commands.Command;

public record RefreshCommand(String refreshToken) implements Command<AuthenticationService.IssuedTokens> {
    @Override public String toString() { return "RefreshCommand[redacted]"; }
}
