package com.jvond.simubank.apis.users.application.features.requestverification;
import com.jvond.simubank.shared.commands.Command;
import java.time.Instant;
import java.util.UUID;
public record RequestVerificationCommand(UUID userId, String email) implements Command<Instant> {
    public RequestVerificationCommand(UUID userId) {
        this(userId, null);
    }
}
