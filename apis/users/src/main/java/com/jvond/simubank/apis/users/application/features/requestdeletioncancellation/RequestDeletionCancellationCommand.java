package com.jvond.simubank.apis.users.application.features.requestdeletioncancellation;
import com.jvond.simubank.shared.commands.Command;
public record RequestDeletionCancellationCommand(String email) implements Command<Void> {
    @Override
    public String toString() {
        return "RequestDeletionCancellationCommand[redacted]";
    }
}
