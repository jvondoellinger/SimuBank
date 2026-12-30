package com.jvond.simubank.apis.payments.adapters.stripe;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.valueobjects.PixCharge;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class StripePixTest {
    private final Payment payment = new Payment(UUID.randomUUID(), UUID.randomUUID(), Payment.Method.PIX,
            Payment.Direction.DEPOSIT, 500, "Pix", Payment.Status.PENDING, null, null, null, null, null,
            0, 0, Instant.now(), Instant.now(), new PixCharge(null, null, null, null));
    private final String response = """
            {"livemode":false,"id":"pi_sandbox","amount":500,"currency":"brl","status":"requires_action",
             "metadata":{"simubank_payment_id":"%s"},"next_action":{"pix_display_qr_code":{
             "data":"payload","image_url_png":"https://example.com/qr.png","expires_at":2000000000,
             "hosted_instructions_url":"https://example.com/pay"}}}
            """.formatted(payment.id());
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test void readsShareableInstructionsAndChecksExpiryBoundary() {
        var result = StripeSandboxGateway.pixResult(payment, mapper.readTree(response));
        assertEquals(Payment.Status.REQUIRES_ACTION, result.status());
        assertEquals("payload", result.pix().copyPaste());
        assertEquals("https://example.com/qr.png", result.pix().qrCodeUrl());
        assertTrue(result.pix().expired(Instant.ofEpochSecond(2000000000)));
        assertFalse(result.pix().expired(Instant.ofEpochSecond(1999999999)));
    }

    @Test void rejectsLiveOrMismatchedIntentsAndNeverSettlesFromCreation() {
        for (String invalid : new String[]{response.replace("false", "true"), response.replace("500,", "501,"),
                response.replace(payment.id().toString(), UUID.randomUUID().toString())}) {
            assertThrows(IllegalStateException.class, () -> StripeSandboxGateway.pixResult(payment, mapper.readTree(invalid)));
        }
        for (String incomplete : new String[]{response.replace("requires_action", "succeeded"), response.replace("payload", "")})
            assertEquals(Payment.Status.REVIEW_REQUIRED,
                    StripeSandboxGateway.pixResult(payment, mapper.readTree(incomplete)).status());
    }
}
