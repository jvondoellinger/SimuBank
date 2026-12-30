package com.jvond.simubank.apis.payments.adapters.stripe;

import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import com.jvond.simubank.shared.payments.PaymentMethod;

import static com.jvond.simubank.apis.payments.adapters.stripe.StripeSandboxGateway.requireSandbox;
import static com.jvond.simubank.apis.payments.adapters.stripe.StripeSandboxGateway.text;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment.Status;
import com.jvond.simubank.apis.payments.domain.ports.PaymentProvider;
import com.jvond.simubank.apis.payments.domain.ports.PaymentStrategy.ProviderResult;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;

@Component
public final class StripePaymentProvider implements PaymentProvider {
    private final StripeSandboxGateway gateway;

    StripePaymentProvider(StripeSandboxGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Mono<ActualPaymentMethod> resolveActualMethod(String intentId) {
        if (!gateway.configured() || intentId == null || !intentId.startsWith("pi_")) {
            return Mono.error(new IllegalStateException("STRIPE_INTENT_REQUIRED"));
        }
        return gateway.get(builder -> builder.path("/payment_intents/{id}")
                        .queryParam("expand[]", "latest_charge")
                        .build(intentId))
                .map(json -> actualMethod(json.path("latest_charge").path("payment_method_details")));
    }

    private ActualPaymentMethod actualMethod(JsonNode details) {
        String type = text(details, "type");
        if (type == null) {
            throw new IllegalStateException("STRIPE_PAYMENT_METHOD_UNAVAILABLE");
        }
        String wallet = text(details.path("card").path("wallet"), "type");
        if (wallet != null) {
            return new ActualPaymentMethod(wallet.toUpperCase(Locale.ROOT));
        }
        String funding = text(details.path("card"), "funding");
        if ("card".equals(type) && "debit".equals(funding)) {
            return ActualPaymentMethod.of(PaymentMethod.DEBIT_CARD);
        }
        if ("card".equals(type) && "credit".equals(funding)) {
            return ActualPaymentMethod.of(PaymentMethod.CREDIT_CARD);
        }
        return new ActualPaymentMethod(type.toUpperCase(Locale.ROOT));
    }

    @Override
    public Mono<Void> closeUnfinished(String intentId, String sessionId, UUID eventId) {
        if (!gateway.configured()) {
            return Mono.error(new IllegalStateException("STRIPE_SANDBOX_NOT_CONFIGURED"));
        }
        if (sessionId != null && sessionId.startsWith("cs_test_")) {
            return gateway.get(builder -> builder.path("/checkout/sessions/{id}").build(sessionId))
                    .filter(session -> "open".equals(text(session, "status")))
                    .flatMap(session -> close("/checkout/sessions/" + sessionId + "/expire",
                            eventId, "STRIPE_CHECKOUT_EXPIRY_FAILED"));
        }
        if (intentId != null && intentId.startsWith("pi_")) {
            return gateway.get(builder -> builder.path("/payment_intents/{id}").build(intentId))
                    .filter(intent -> {
                        String status = text(intent, "status");
                        return !"succeeded".equals(status) && !"canceled".equals(status);
                    })
                    .flatMap(intent -> close("/payment_intents/" + intentId + "/cancel",
                            eventId, "STRIPE_INTENT_CANCELLATION_PENDING"));
        }
        return Mono.empty();
    }

    private Mono<Void> close(String path, UUID eventId, String failure) {
        return gateway.post(path, "erase-" + eventId, new LinkedMultiValueMap<>())
                .doOnNext(result -> {
                    if (result.has("error")) {
                        throw new IllegalStateException(failure);
                    }
                    requireSandbox(result);
                })
                .then();
    }

    @Override
    public Mono<ProviderResult> refund(Payment payment) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("payment_intent", payment.intentId());
        form.add("amount", Long.toString(payment.amount() - payment.refundedAmount()));
        return gateway.post("/refunds", "refund-" + payment.id(), form)
                .map(result -> {
                    String code = text(result.path("error"), "code");
                    Status target = result.has("error") ? Status.REVIEW_REQUIRED : switch (text(result, "status")) {
                        case "succeeded" -> Status.REFUNDED;
                        case "pending" -> Status.REFUND_PENDING;
                        case null, default -> Status.REVIEW_REQUIRED;
                    };
                    return new ProviderResult(target, payment.intentId(), payment.sessionId(), null, code);
                });
    }
}
