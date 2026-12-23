package com.jvond.simubank.apis.authentication.application.features.revokeusersession;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.shared.commands.Command;
public record RevokeUserSessionCommand(String accessToken, java.util.UUID userId, java.util.UUID sessionId) implements Command<Void> {
    @Override public String toString() { return "RevokeUserSessionCommand[redacted]"; }
}
