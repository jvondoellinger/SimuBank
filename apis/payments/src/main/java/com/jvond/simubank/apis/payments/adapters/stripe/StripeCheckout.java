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
final class StripeCheckout {
    enum Method {
        CARD, PIX, BOLETO
    }

    private final StripeSandboxGateway gateway;
    private final String successUrl;
    private final String cancelUrl;

    StripeCheckout(
            StripeSandboxGateway gateway,
            @Value("${banking.payments.stripe.checkout-success-url:http://localhost:3000/payments/success}") String successUrl,
            @Value("${banking.payments.stripe.checkout-cancel-url:http://localhost:3000/payments/cancel}") String cancelUrl) {
        this.gateway = gateway;
        this.successUrl = successUrl;
        this.cancelUrl = cancelUrl;
    }

    boolean configured() {
        return gateway.configured();
    }

    Mono<ProviderResult> start(PaymentIntent intent, Method... excludedMethods) {
        String id = intent.id().toString();
        var form = new LinkedMultiValueMap<String, String>();
        form.add("mode", "payment");
        form.add("success_url", successUrl);
        form.add("cancel_url", cancelUrl);
        for (Method excluded : excludedMethods) {
            form.add("excluded_payment_method_types[]", excluded.name().toLowerCase(Locale.ROOT));
        }
        form.add("integration_identifier", "simubank-checkout-vznqkhxu");
        form.add("metadata[simubank_payment_id]", id);
        form.add("payment_intent_data[metadata][simubank_payment_id]", id);
        form.add("line_items[0][price_data][currency]", intent.amount().currency().getCurrencyCode().toLowerCase(Locale.ROOT));
        form.add("line_items[0][price_data][unit_amount]", Long.toString(intent.amount().minorUnits()));
        form.add("line_items[0][price_data][product_data][name]", "SimuBank sandbox transaction");
        form.add("line_items[0][quantity]", "1");
        return gateway.post("/checkout/sessions", id, form).map(this::result);
    }

    private ProviderResult result(JsonNode response) {
        if (response.has("error")) {
            return new ProviderResult(Status.FAILED, null, null, null, text(response.path("error"), "code"));
        }
        requireSandbox(response);
        return new ProviderResult(
                Status.REQUIRES_ACTION,
                text(response, "payment_intent"),
                text(response, "id"),
                text(response, "url"),
                null);
    }
}
