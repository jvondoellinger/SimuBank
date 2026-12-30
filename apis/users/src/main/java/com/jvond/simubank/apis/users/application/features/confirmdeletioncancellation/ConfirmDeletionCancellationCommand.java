package com.jvond.simubank.apis.users.application.features.confirmdeletioncancellation;
import com.jvond.simubank.shared.commands.Command;
public record ConfirmDeletionCancellationCommand(String email, String code) implements Command<Void> {
    @Override
    public String toString() {
        return "ConfirmDeletionCancellationCommand[redacted]";
    }
}
