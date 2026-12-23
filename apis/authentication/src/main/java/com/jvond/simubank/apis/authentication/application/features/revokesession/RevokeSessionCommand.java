package com.jvond.simubank.apis.authentication.application.features.revokesession;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.shared.commands.Command;

public record RevokeSessionCommand(String accessToken, java.util.UUID sessionId) implements Command<Boolean> {
    @Override public String toString() { return "RevokeSessionCommand[redacted]"; }
}
