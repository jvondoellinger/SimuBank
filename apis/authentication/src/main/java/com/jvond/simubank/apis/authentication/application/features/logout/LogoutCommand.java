package com.jvond.simubank.apis.authentication.application.features.logout;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.apis.authentication.domain.valueobjects.AuthenticationToken;
import com.jvond.simubank.shared.commands.Command;

public record LogoutCommand(AuthenticationToken token) implements Command<Void> {
    @Override
    public String toString() {
        return "LogoutCommand[redacted]";
    }
}
