package com.jvond.simubank.apis.users.application.features.changeuserpassword;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.shared.commands.Command;
import java.util.UUID;
public record ChangeUserPasswordCommand(UUID userId, String currentPassword, String newPassword)
    implements
        Command<User> {
    @Override
    public String toString() {
        return "ChangeUserPasswordCommand[redacted]";
    }
}
