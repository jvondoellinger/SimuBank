package com.jvond.simubank.apis.authentication.configs;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.time.Duration;
import java.util.Objects;

@ConfigurationProperties("authentication")
public record AuthenticationProperties(String issuer, String audience, String signingKey, String encryptionKey,
                                       Duration accessLifetime, Duration renewAfter, Duration refreshLifetime,
                                       Duration maxSessionLifetime) {
    public AuthenticationProperties {
        Objects.requireNonNull(issuer);
        Objects.requireNonNull(audience);
        if (issuer.isBlank() || audience.isBlank() || !positive(accessLifetime) || !positive(renewAfter)
                || !positive(refreshLifetime) || !positive(maxSessionLifetime)
                || renewAfter.compareTo(accessLifetime) >= 0 || accessLifetime.compareTo(refreshLifetime) >= 0
                || refreshLifetime.compareTo(maxSessionLifetime) > 0) {
            throw new IllegalArgumentException("Invalid authentication token configuration.");
        }
    }

    private static boolean positive(Duration value) {
        return value != null && value.toSeconds() > 0 && value.getNano() == 0;
    }

    @Override public String toString() { return "AuthenticationProperties[redacted]"; }
}
