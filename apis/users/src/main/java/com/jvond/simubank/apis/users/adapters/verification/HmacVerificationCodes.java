package com.jvond.simubank.apis.users.adapters.verification;

import com.jvond.simubank.apis.users.domain.ports.VerificationCodes;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Component
public final class HmacVerificationCodes implements VerificationCodes {
    private final SecureRandom random = new SecureRandom();
    private final byte[] secret;

    public HmacVerificationCodes(@Value("${users.verification.secret}") String secret) {
        if (secret == null || secret.length() < 32) {
            throw new IllegalArgumentException("Verification secret must contain at least 32 characters.");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String generate() {
        return String.format(Locale.ROOT, "%08d", random.nextInt(100_000_000));
    }

    public String digest(UUID userId, Email email, String code) {
        return digestValue(userId + ":" + email.value() + ":" + code);
    }

    @Override
    public String passwordRecoveryDigest(UUID userId, Email email, String code) {
        return digestValue("password-recovery:" + userId + ":" + email.value() + ":" + code);
    }

    @Override
    public String deletionCancellationDigest(UUID userId, Email email, String code) {
        return digestValue("deletion-cancellation:" + userId + ":" + email.value() + ":" + code);
    }

    private String digestValue(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("Verification digest is unavailable.", error);
        }
    }
}
