package com.jvond.simubank.apis.clients.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.UUID;

@Component
final class ClientChangeCodes {
    private final byte[] key;

    ClientChangeCodes(
        @Value("${banking.clients.verification.secret:${users.verification.secret}}") String secret) {
        key = secret.getBytes(StandardCharsets.UTF_8);
        if (key.length < 32)
            throw new IllegalArgumentException("CLIENT_VERIFICATION_SECRET_TOO_SHORT");
    }

    String code(UUID requestId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] bytes = mac.doFinal(("client-change-v1:" + requestId).getBytes(StandardCharsets.UTF_8));
            long value = ByteBuffer.wrap(bytes).getLong() & Long.MAX_VALUE;
            return String.format(Locale.ROOT, "%08d", value % 100_000_000);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("CLIENT_CODE_GENERATION_FAILED", e);
        }
    }

    boolean matches(UUID requestId, String supplied) {
        return supplied != null && supplied.matches("[0-9]{8}") && MessageDigest
            .isEqual(code(requestId).getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8));
    }
}
