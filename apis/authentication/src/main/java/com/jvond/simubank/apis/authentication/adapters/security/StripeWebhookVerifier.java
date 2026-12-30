package com.jvond.simubank.apis.authentication.adapters.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;

@Component
final class StripeWebhookVerifier {
    private final List<String> keys;
    private final Set<String> allowedIps;
    private final Duration tolerance;

    StripeWebhookVerifier(
        @Value("${authentication.stripe-webhook.current-signing-key:}") String current,
        @Value("${authentication.stripe-webhook.next-signing-key:}") String next,
        @Value("${authentication.stripe-webhook.allowed-ips:}") String allowedIps,
        @Value("${authentication.stripe-webhook.timestamp-tolerance:5m}") Duration tolerance) {
        this.keys = java.util.stream.Stream.of(current, next).filter(key -> !key.isBlank()).toList();
        this.allowedIps = Set
            .copyOf(Arrays.stream(allowedIps.split(",")).map(String::strip).filter(ip -> !ip.isEmpty()).toList());
        this.tolerance = tolerance;
        if (keys.stream().anyMatch(key -> !key.startsWith("whsec_") || key.length() < 16) || tolerance.isNegative()
            || tolerance.isZero())
            throw new IllegalArgumentException("INVALID_STRIPE_WEBHOOK_CONFIGURATION");
    }

    boolean allows(String ip) {
        return !keys.isEmpty() && allowedIps.contains(ip);
    }

    boolean verify(String header, byte[] body, Instant now) {
        if (header == null || header.length() > 4096)
            return false;
        try {
            var timestamps = new ArrayList<Long>();
            var signatures = new ArrayList<byte[]>();
            for (String part : header.split(",")) {
                String[] pair = part.strip().split("=", 2);
                if (pair.length != 2)
                    continue;
                if (pair[0].equals("t"))
                    timestamps.add(Long.parseLong(pair[1]));
                if (pair[0].equals("v1") && pair[1].matches("[0-9a-fA-F]{64}"))
                    signatures.add(HexFormat.of().parseHex(pair[1]));
            }
            if (timestamps.size() != 1 || signatures.isEmpty())
                return false;
            long timestamp = timestamps.getFirst();
            if (Duration.between(Instant.ofEpochSecond(timestamp), now).abs().compareTo(tolerance) > 0)
                return false;
            byte[] prefix = (timestamp + ".").getBytes(StandardCharsets.UTF_8);
            for (String key : keys) {
                Mac mac = Mac.getInstance("HmacSHA256");
                mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
                mac.update(prefix);
                byte[] expected = mac.doFinal(body);
                for (byte[] signature : signatures)
                    if (MessageDigest.isEqual(expected, signature))
                        return true;
            }
            return false;
        } catch (IllegalArgumentException | DateTimeException | GeneralSecurityException e) {
            return false;
        }
    }
}
