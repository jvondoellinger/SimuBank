package com.jvond.simubank.apis.payments.application;

import java.util.Currency;
import java.util.Locale;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment.Status;
import tools.jackson.databind.JsonNode;
import java.util.UUID;

public record StripeEvent(
    String id,
    String type,
    UUID paymentId,
    String intentId,
    String sessionId,
    Currency currency,
    long amount,
    long refunded,
    Status target) {
    public static StripeEvent parse(JsonNode event) {
        if (!event.has("livemode") || event.path("livemode").asBoolean(true))
            throw new IllegalArgumentException("STRIPE_LIVE_EVENT_REJECTED");
        String id = text(event, "id"), type = text(event, "type");
        if (id == null || !id.startsWith("evt_") || type == null)
            throw new IllegalArgumentException("INVALID_STRIPE_EVENT");
        JsonNode object = event.path("data").path("object");
        if (object.has("livemode") && object.path("livemode").asBoolean(true))
            throw new IllegalArgumentException("STRIPE_LIVE_EVENT_REJECTED");
        String reference = text(object.path("metadata"), "simubank_payment_id");
        UUID paymentId = reference == null ? null : UUID.fromString(reference);
        String intent = type.startsWith("payment_intent.") ? text(object, "id") : text(object, "payment_intent");
        String session = type.startsWith("checkout.session.") ? text(object, "id") : null;
        long amount = object.path(session == null ? "amount" : "amount_total").asLong(-1);
        String code = text(object, "currency");
        Currency currency = code == null ? null : Currency.getInstance(code.toUpperCase(Locale.ROOT));
        Status target = switch (type) {
            case "payment_intent.succeeded", "checkout.session.async_payment_succeeded" -> Status.SUCCEEDED;
            case "checkout.session.completed" ->
                "paid".equals(text(object, "payment_status")) ? Status.SUCCEEDED : Status.PROCESSING;
            case "payment_intent.processing" -> Status.PROCESSING;
            case "payment_intent.requires_action" -> Status.REQUIRES_ACTION;
            case "payment_intent.payment_failed", "checkout.session.async_payment_failed" -> Status.FAILED;
            case "payment_intent.canceled", "checkout.session.expired" -> Status.CANCELED;
            case "charge.refunded" -> Status.REFUNDED;
            case "charge.dispute.created" -> Status.DISPUTED;
            case "charge.dispute.closed", "refund.failed" -> Status.REVIEW_REQUIRED;
            default -> null;
        };
        return new StripeEvent(id, type, paymentId, intent, session, currency, amount,
            object.path("amount_refunded").asLong(0), target);
    }

    private static String text(JsonNode node, String name) {
        JsonNode value = node.path(name);
        return value.isString() ? value.asText() : null;
    }
}
