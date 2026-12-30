package com.jvond.simubank.apis.payments.adapters.stripe;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.ports.PaymentStrategy.ProviderResult;
import com.jvond.simubank.apis.payments.domain.valueobjects.PaymentIntent;
import com.jvond.simubank.apis.payments.domain.valueobjects.PixCharge;
import java.time.Instant;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import reactor.core.publisher.Mono;
import static com.jvond.simubank.apis.payments.adapters.stripe.StripeSandboxGateway.requireSandbox;
import static com.jvond.simubank.apis.payments.adapters.stripe.StripeSandboxGateway.text;
import tools.jackson.databind.JsonNode;

@Component
public final class StripePix {
	private final StripeSandboxGateway gateway;

	StripePix(StripeSandboxGateway gateway) {
		this.gateway = gateway;
	}

	public Mono<ProviderResult> start(PaymentIntent payment) {
		var form = new LinkedMultiValueMap<String, String>();
		form.add("amount", Long.toString(payment.amount().minorUnits()));
		form.add("currency", payment.amount().currency().getCurrencyCode().toLowerCase(Locale.ROOT));
		form.add("confirm", "true");
		String method = payment.method().name().toLowerCase(Locale.ROOT);
		form.add("allowed_payment_method_types[]", method);
		form.add("payment_method_data[type]", method);
		// The payer may be unknown when sharing a code. Only use synthetic sandbox details.
		form.add("payment_method_data[billing_details][name]", "SimuBank Sandbox");
		form.add("payment_method_data[billing_details][email]", "pix@example.com");
		form.add("payment_method_data[billing_details][address][country]", "BR");
		form.add("metadata[simubank_payment_id]", payment.id().toString());

		return gateway.post("/payment_intents", payment.id().toString(), form)
			.map(result -> pixResult(payment, result));
	}

	static ProviderResult pixResult(PaymentIntent payment, JsonNode result) {
		if (result.has("error")) {
			return new ProviderResult(
				Payment.Status.FAILED,
				null,
				null,
				null,
				text(result.path("error"), "code")
			);
		}

		requireSandbox(result);
		String intent = text(result, "id");

		if (intent == null || !intent.startsWith("pi_") || result.path("amount").asLong(-1) != payment.amount()
			.minorUnits() || !payment.amount().currency().getCurrencyCode().equalsIgnoreCase(text(result, "currency"))
			|| !payment.id().toString().equals(text(result.path("metadata"), "simubank_payment_id"))) {
			throw new IllegalStateException("INVALID_PIX_INTENT");
		}

		JsonNode qr = result.path("next_action").path("pix_display_qr_code");
		String code = text(qr, "data");
		String image = text(qr, "image_url_png");
		long expiry = qr.path("expires_at").asLong(0);

		if (!"requires_action".equals(text(result, "status")) || code == null || code.isBlank() || image == null
			|| !image.startsWith("https://") || expiry <= 0) {
			return new ProviderResult(
				Payment.Status.REVIEW_REQUIRED,
				intent,
				null,
				null,
				"PIX_INSTRUCTIONS_UNAVAILABLE"
			);
		}

		var pix = new PixCharge(
			null,
			code,
			image,
			Instant.ofEpochSecond(expiry)
		);

		return new ProviderResult(
			Payment.Status.REQUIRES_ACTION,
			intent,
			null,
			text(qr, "hosted_instructions_url"),
			null,
			pix
		);
	}

}
