package com.jvond.simubank.apis.clients.application.features.requestclientchange;

import java.util.UUID;
import com.jvond.simubank.apis.clients.domain.valueobjects.ClientChange;
import com.jvond.simubank.shared.commands.Command;

public record RequestClientChangeCommand(UUID userId, ClientChange proposed) implements Command<UUID> {
    @Override
    public String toString() {
        return "RequestClientChangeCommand[redacted]";
    }
}
