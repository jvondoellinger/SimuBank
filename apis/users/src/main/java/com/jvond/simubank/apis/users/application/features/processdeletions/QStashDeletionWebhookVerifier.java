package com.jvond.simubank.apis.users.application.features.processdeletions;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;

@Component
public final class QStashDeletionWebhookVerifier {
    private final String currentKey;
    private final String nextKey;
    private final String destination;
    private final ObjectMapper json;

    public QStashDeletionWebhookVerifier(
            @Value("${users.deletion.webhook.current-signing-key:}") String currentKey,
            @Value("${users.deletion.webhook.next-signing-key:}") String nextKey,
            @Value("${users.deletion.webhook.url:}") String destination,
            ObjectMapper json) {
        this.currentKey = currentKey;
        this.nextKey = nextKey;
        this.destination = destination;
        this.json = json;
    }

    public boolean verify(String signature, byte[] body) {
        if (currentKey.isBlank() || nextKey.isBlank() || destination.isBlank()
                || signature == null || signature.isBlank() || signature.length() > 8192) {
            return false;
        }
        try {
            String[] parts = signature.split("\\.", -1);
            if (parts.length != 3) {
                return false;
            }
            Base64.Decoder decoder = Base64.getUrlDecoder();
            JsonNode header = json.readTree(decoder.decode(parts[0]));
            if (header == null || !header.isObject() || !"HS256".equals(header.path("alg").stringValue(""))) {
                return false;
            }
            byte[] signed = (parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII);
            byte[] supplied = decoder.decode(parts[2]);
            if (!matches(currentKey, signed, supplied) && !matches(nextKey, signed, supplied)) {
                return false;
            }
            JsonNode claims = json.readTree(decoder.decode(parts[1]));
            if (claims == null || !claims.isObject()) {
                return false;
            }
            JsonNode expires = claims.path("exp");
            JsonNode notBefore = claims.path("nbf");
            long now = Instant.now().getEpochSecond();
            if (!"Upstash".equals(claims.path("iss").stringValue(""))
                    || !destination.equals(claims.path("sub").stringValue(""))
                    || !expires.isIntegralNumber() || !expires.canConvertToLong()
                    || !notBefore.isIntegralNumber() || !notBefore.canConvertToLong()
                    || expires.longValue() <= now || notBefore.longValue() > now) {
                return false;
            }
            byte[] bodyHash = MessageDigest.getInstance("SHA-256").digest(body);
            return MessageDigest.isEqual(bodyHash, decoder.decode(claims.path("body").stringValue("")));
        } catch (IllegalArgumentException | JacksonException | GeneralSecurityException invalid) {
            return false;
        }
    }

    private static boolean matches(String key, byte[] signed, byte[] supplied)
            throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return MessageDigest.isEqual(mac.doFinal(signed), supplied);
    }
}
