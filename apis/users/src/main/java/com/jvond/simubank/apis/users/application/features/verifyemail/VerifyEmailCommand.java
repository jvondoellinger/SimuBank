package com.jvond.simubank.apis.users.application.features.verifyemail;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.shared.commands.Command;
import java.util.UUID;
public record VerifyEmailCommand(UUID userId, String code, String email) implements Command<User> {
    public VerifyEmailCommand(UUID userId, String code) {
        this(userId, code, null);
    }
}
