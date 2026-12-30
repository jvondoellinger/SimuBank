package com.jvond.simubank.apis.users.application.features.registeruser;
import com.jvond.simubank.shared.commands.Command;
public record RegisterUserCommand(String email, String displayName, String password)
    implements
        Command<RegisterUserResponse> {
    @Override
    public String toString() {
        return "RegisterUserCommand[redacted]";
    }
}
