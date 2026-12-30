package com.jvond.simubank.apis.users.adapters.verification;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class HmacVerificationCodesTest {
    @Test
    void generatesEightDigitsAndBindsDigestToUserEmailAndCode() {
        var codes = new HmacVerificationCodes("test-secret-with-at-least-32-characters");
        for (int i = 0; i < 100; i++) {
            assertTrue(codes.generate().matches("[0-9]{8}"));
        }
        UUID id = UUID.randomUUID();
        var email = new Email("one@example.com");
        String digest = codes.digest(id, email, "00000001");
        assertTrue(digest.matches("[a-f0-9]{64}"));
        assertEquals(digest, codes.digest(id, new Email("ONE@EXAMPLE.COM"), "00000001"));
        assertNotEquals(digest, codes.digest(UUID.randomUUID(), email, "00000001"));
        assertNotEquals(digest, codes.digest(id, new Email("two@example.com"), "00000001"));
        assertNotEquals(digest, codes.digest(id, email, "00000002"));
        assertNotEquals(digest, codes.passwordRecoveryDigest(id, email, "00000001"));
        assertEquals(codes.passwordRecoveryDigest(id, email, "00000001"),
            codes.passwordRecoveryDigest(id, email, "00000001"));
        assertThrows(IllegalArgumentException.class, () -> new HmacVerificationCodes("short"));
    }
}
