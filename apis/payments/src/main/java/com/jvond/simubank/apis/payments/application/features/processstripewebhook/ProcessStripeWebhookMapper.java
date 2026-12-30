package com.jvond.simubank.apis.payments.application.features.processstripewebhook;

import com.jvond.simubank.apis.payments.application.StripeEvent;
import tools.jackson.databind.JsonNode;
final class ProcessStripeWebhookMapper {
    private ProcessStripeWebhookMapper() {
    }

    static ProcessStripeWebhookCommand toCommand(JsonNode raw) {
        return new ProcessStripeWebhookCommand(StripeEvent.parse(raw));
    }
}
