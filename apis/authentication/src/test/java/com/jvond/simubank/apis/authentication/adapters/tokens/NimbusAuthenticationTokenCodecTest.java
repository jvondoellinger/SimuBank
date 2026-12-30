package com.jvond.simubank.apis.authentication.adapters.tokens;

import com.jvond.simubank.apis.authentication.configs.AuthenticationProperties;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import com.jvond.simubank.apis.authentication.domain.valueobjects.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

class NimbusAuthenticationTokenCodecTest {
    private final AuthenticationProperties properties = new AuthenticationProperties("issuer", "audience",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", "AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE=",
        Duration.ofMinutes(15), Duration.ofMinutes(10), Duration.ofDays(7), Duration.ofDays(30));
    private final Instant issued = Instant.parse("2026-01-01T00:00:00Z");
    private final AuthenticationToken token = new AuthenticationToken(UUID.randomUUID(), UUID.randomUUID(), 3,
        UUID.randomUUID(), TokenKind.ACCESS, 4, issued, issued.plusSeconds(900), issued.plus(Duration.ofDays(30)));
    private final NimbusAuthenticationTokenCodec codec = new NimbusAuthenticationTokenCodec(properties,
        Clock.fixed(issued, ZoneOffset.UTC));

    @Test
    void roundTripPreservesClaimsAndEncryptsTheirContents() {
        String encoded = codec.encode(token);
        assertEquals(5, encoded.split("\\.", -1).length);
        assertFalse(encoded.contains(token.userId().toString()));
        assertEquals(token, codec.decode(encoded, TokenKind.ACCESS));
    }

    @Test
    void expiredTokenReportsSpecificError() {
        String encoded = codec.encode(token);
        var later = new NimbusAuthenticationTokenCodec(properties, Clock.fixed(token.expiresAt(), ZoneOffset.UTC));
        assertEquals(EXPIRED_TOKEN,
            assertThrows(AuthenticationException.class, () -> later.decode(encoded, TokenKind.ACCESS)).reason());
    }

    @Test
    void changedCiphertextAndWrongTokenKindReportInvalidToken() {
        String encoded = codec.encode(token);
        String[] parts = encoded.split("\\.", -1);
        parts[3] = (parts[3].startsWith("A") ? "B" : "A") + parts[3].substring(1);
        assertEquals(INVALID_TOKEN, assertThrows(AuthenticationException.class,
            () -> codec.decode(String.join(".", parts), TokenKind.ACCESS)).reason());
        assertEquals(INVALID_TOKEN,
            assertThrows(AuthenticationException.class, () -> codec.decode(encoded, TokenKind.REFRESH)).reason());
    }
}
