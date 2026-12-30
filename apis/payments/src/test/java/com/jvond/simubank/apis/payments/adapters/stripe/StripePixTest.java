package com.jvond.simubank.apis.payments.adapters.stripe;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.valueobjects.PaymentIntent;
import com.jvond.simubank.shared.money.Money;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import tools.jackson.databind.json.JsonMapper;

class StripePixTest {
	private final PaymentIntent payment = new PaymentIntent(
		UUID.randomUUID(),
		Payment.Method.PIX,
		Money.brl(500),
		null,
		true
	);
	private final String response = """
            {"livemode":false,"id":"pi_sandbox","amount":500,"currency":"brl","status":"requires_action",
             "metadata":{"simubank_payment_id":"%s"},"next_action":{"pix_display_qr_code":{
             "data":"payload","image_url_png":"https://example.com/qr.png","expires_at":2000000000,
             "hosted_instructions_url":"https://example.com/pay"}}}
            """.formatted(payment.id());
	private final JsonMapper mapper = JsonMapper.builder().build();

	@Test
	void readsShareableInstructionsAndChecksExpiryBoundary() {
		var result = StripePix.pixResult(payment, mapper.readTree(response));
		assertEquals(Payment.Status.REQUIRES_ACTION, result.status());
		assertEquals("payload", result.pix().copyPaste());
		assertEquals("https://example.com/qr.png", result.pix().qrCodeUrl());
		assertTrue(result.pix().expired(Instant.ofEpochSecond(2000000000)));
		assertFalse(result.pix().expired(Instant.ofEpochSecond(1999999999)));
	}

	@Test
	void rejectsLiveOrMismatchedIntentsAndNeverSettlesFromCreation() {
		for (String invalid : new String[]{response.replace("false", "true"), response.replace("500,", "501,"), response
			.replace(payment.id().toString(), UUID.randomUUID().toString())}) {
			assertThrows(IllegalStateException.class, () -> StripePix.pixResult(payment, mapper.readTree(invalid)));
		}

		for (String incomplete : new String[]{response.replace("requires_action", "succeeded"), response.replace(
			"payload",
			""
		)}) {
			assertEquals(
				Payment.Status.REVIEW_REQUIRED,
				StripePix.pixResult(payment, mapper.readTree(incomplete)).status()
			);
		}
	}
}
