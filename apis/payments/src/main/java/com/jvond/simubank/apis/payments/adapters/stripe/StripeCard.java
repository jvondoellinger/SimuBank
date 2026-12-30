package com.jvond.simubank.apis.payments.adapters.stripe;

import static com.jvond.simubank.apis.payments.adapters.stripe.StripeSandboxGateway.requireSandbox;
import static com.jvond.simubank.apis.payments.adapters.stripe.StripeSandboxGateway.text;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment.Status;
import com.jvond.simubank.apis.payments.domain.ports.PaymentStrategy.ProviderResult;
import com.jvond.simubank.apis.payments.domain.valueobjects.PaymentIntent;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;

@Component
final class StripeCard {
    private final StripeSandboxGateway gateway;
    private final String declinedCard;

    StripeCard(
            StripeSandboxGateway gateway,
            @Value("${banking.payments.roulette.declined-test-method:pm_card_visa_chargeDeclined}") String declinedCard) {
        this.gateway = gateway;
        this.declinedCard = testMethod(declinedCard);
    }

    static String testMethod(String method) {
        if (!method.startsWith("pm_card_")) {
            throw new IllegalArgumentException("STRIPE_TEST_PAYMENT_METHOD_REQUIRED");
        }
        return method;
    }

    boolean configured() {
        return gateway.configured();
    }

    Mono<ProviderResult> start(PaymentIntent intent, String approvedCard) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("amount", Long.toString(intent.amount().minorUnits()));
        form.add("currency", intent.amount().currency().getCurrencyCode().toLowerCase(Locale.ROOT));
        form.add("allowed_payment_method_types[]", "card");
        form.add("confirm", "true");
        form.add("payment_method", intent.expectedSuccess() ? approvedCard : declinedCard);
        form.add("metadata[simubank_payment_id]", intent.id().toString());
        return gateway.post("/payment_intents", intent.id().toString(), form).map(this::result);
    }

    private ProviderResult result(JsonNode response) {
        if (response.has("error")) {
            JsonNode error = response.path("error");
            JsonNode intent = error.path("payment_intent");
            if (!intent.isMissingNode() && !intent.isNull()) {
                requireSandbox(intent);
            }
            return new ProviderResult(Status.FAILED, text(intent, "id"), null, null, text(error, "code"));
        }
        requireSandbox(response);
        Status status = switch (text(response, "status")) {
            case "succeeded" -> Status.SUCCEEDED;
            case "processing", "requires_capture" -> Status.PROCESSING;
            case "requires_action", "requires_confirmation" -> Status.REQUIRES_ACTION;
            case "requires_payment_method" -> Status.FAILED;
            case "canceled" -> Status.CANCELED;
            case null, default -> Status.REVIEW_REQUIRED;
        };
        return new ProviderResult(status, text(response, "id"), null, null, null);
    }
}
