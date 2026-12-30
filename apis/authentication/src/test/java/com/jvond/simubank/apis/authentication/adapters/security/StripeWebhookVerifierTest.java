package com.jvond.simubank.apis.authentication.adapters.security;

import org.junit.jupiter.api.Test;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.HexFormat;
import static org.junit.jupiter.api.Assertions.*;

class StripeWebhookVerifierTest {
    private final String current = "whsec_test_current_secret";
    private final String next = "whsec_test_next_secret";
    private final StripeWebhookVerifier verifier = new StripeWebhookVerifier(current, next, "3.18.12.63",
        Duration.ofMinutes(5));
    private final Instant now = Instant.parse("2026-01-01T12:00:00Z");
    private final byte[] body = "{\"id\":\"evt_test\"}".getBytes(StandardCharsets.UTF_8);

    @Test
    void acceptsCurrentAndNextKeysWithVerifiedSource() throws Exception {
        assertTrue(verifier.allows("3.18.12.63"));
        assertFalse(verifier.allows("127.0.0.1"));
        assertTrue(verifier.verify(sign(current, now, body), body, now));
        assertTrue(verifier.verify(sign(next, now, body), body, now));
    }

    @Test
    void rejectsTamperingExpiredSignaturesAndUnconfiguredKeys() throws Exception {
        assertFalse(verifier.verify(sign(current, now, body), "modified".getBytes(StandardCharsets.UTF_8), now));
        assertFalse(verifier.verify(sign(current, now.minusSeconds(301), body), body, now));
        assertFalse(verifier.verify(sign("whsec_different_secret", now, body), body, now));
        assertFalse(new StripeWebhookVerifier("", "", "3.18.12.63", Duration.ofMinutes(5)).allows("3.18.12.63"));
    }

    private String sign(String key, Instant timestamp, byte[] body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        mac.update((timestamp.getEpochSecond() + ".").getBytes(StandardCharsets.UTF_8));
        return "t=" + timestamp.getEpochSecond() + ",v1=" + HexFormat.of().formatHex(mac.doFinal(body));
    }
}
