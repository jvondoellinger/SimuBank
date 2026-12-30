package com.jvond.simubank.apis.payments.application.features.processstripewebhook;

import com.jvond.simubank.apis.payments.application.StripeEvent;
import com.jvond.simubank.shared.commands.Command;

public record ProcessStripeWebhookCommand(StripeEvent event) implements Command<Void> {
    @Override
    public String toString() {
        return "ProcessStripeWebhookCommand[redacted]";
    }
}
