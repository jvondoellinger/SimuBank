package com.jvond.simubank.apis.users.application.features.createuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.shared.commands.Command;

public record CreateUserCommand(String email, String displayName, String password) implements Command<User> {
    @Override
    public String toString() {
        return "CreateUserCommand[redacted]";
    }
}
