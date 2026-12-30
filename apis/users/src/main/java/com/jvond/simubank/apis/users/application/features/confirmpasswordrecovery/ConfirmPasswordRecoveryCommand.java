package com.jvond.simubank.apis.users.application.features.confirmpasswordrecovery;

import com.jvond.simubank.shared.commands.Command;

public record ConfirmPasswordRecoveryCommand(String email, String code, String newPassword)
    implements
        Command<Void> {
    @Override
    public String toString() {
        return "ConfirmPasswordRecoveryCommand[redacted]";
    }
}
