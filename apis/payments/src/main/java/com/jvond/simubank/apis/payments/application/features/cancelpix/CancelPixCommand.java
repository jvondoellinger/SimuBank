package com.jvond.simubank.apis.payments.application.features.cancelpix;

import java.util.UUID;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.commands.Command;

public record CancelPixCommand(UUID userId, UUID id) implements Command<Payment> {
    @Override public String toString() { return "CancelPixCommand[redacted]"; }
}
