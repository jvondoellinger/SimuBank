package com.jvond.simubank.apis.authentication.application.features.revokeusersession;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.apis.authentication.domain.valueobjects.AuthenticationToken;
import com.jvond.simubank.shared.commands.Command;
public record RevokeUserSessionCommand(AuthenticationToken token, java.util.UUID userId, java.util.UUID sessionId)
    implements
        Command<Void> {
    @Override
    public String toString() {
        return "RevokeUserSessionCommand[redacted]";
    }
}
