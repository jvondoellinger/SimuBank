package com.jvond.simubank.apis.users.adapters.verification;

import com.jvond.simubank.apis.users.domain.ports.VerificationCodes;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.xml.crypto.AlgorithmMethod;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

import static javax.xml.crypto.dsig.DigestMethod.SHA256;

@Component
public final class HmacVerificationCodes implements VerificationCodes {
    private final SecureRandom random = new SecureRandom();
    private final byte[] secret;
    public HmacVerificationCodes(@Value("${users.verification.secret}") String secret) {
        if (secret == null || secret.length() < 32) { throw new IllegalArgumentException("Verification secret must contain at least 32 characters."); }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }
    public String generate() { return String.format(Locale.ROOT, "%08d", random.nextInt(100_000_000)); }
    public String digest(UUID userId, Email email, String code) {
        try {
            Mac mac = Mac.getInstance(SHA256);
            mac.init(new SecretKeySpec(secret, SHA256));
            return HexFormat.of().formatHex(mac.doFinal((userId + ":" + email.value() + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException error) { throw new IllegalStateException("Verification digest is unavailable.", error); }
    }
}
