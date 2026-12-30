package com.jvond.simubank.apis.users.application.features.requestpasswordrecovery;

import com.jvond.simubank.shared.commands.Command;

public record RequestPasswordRecoveryCommand(String email) implements Command<Void> {
    @Override
    public String toString() {
        return "RequestPasswordRecoveryCommand[redacted]";
    }
}
