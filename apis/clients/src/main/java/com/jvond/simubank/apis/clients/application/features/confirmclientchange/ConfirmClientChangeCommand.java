package com.jvond.simubank.apis.clients.application.features.confirmclientchange;

import java.util.UUID;
import com.jvond.simubank.shared.commands.Command;

public record ConfirmClientChangeCommand(UUID userId, UUID requestId, String code) implements Command<Void> {
    @Override
    public String toString() {
        return "ConfirmClientChangeCommand[redacted]";
    }
}
