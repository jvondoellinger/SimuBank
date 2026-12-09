package com.jvond.simubank.shared.configs;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import java.net.URI;
import java.time.Duration;
import java.util.Set;

/**
 * <p><strong>en-US:</strong> Immutable, validated SimpleMail configuration bound from external
 * properties. Its string representation hides configuration values.</p>
 * <p><strong>pt-BR:</strong> Configuração imutável e validada do SimpleMail vinculada a propriedades
 * externas. Sua representação textual oculta os valores de configuração.</p>
 */
@ConfigurationProperties("shared.email.simplemail")
public record SimpleMailProperties(URI endpoint, String apiKey, String sender,
                                   @DefaultValue("false") boolean devMode,
                                   @DefaultValue("5s") Duration timeout) {
    public SimpleMailProperties {
        boolean loopback = endpoint != null && Set.of("localhost", "127.0.0.1", "[::1]")
                .contains(endpoint.getHost() == null ? "" : endpoint.getHost());
        if (endpoint == null || endpoint.getHost() == null || endpoint.getUserInfo() != null
                || endpoint.getQuery() != null || endpoint.getFragment() != null
                || !("https".equalsIgnoreCase(endpoint.getScheme()) || (loopback && "http".equalsIgnoreCase(endpoint.getScheme())))) {
            throw new IllegalArgumentException("SIMPLEMAIL_API_URL must be an HTTPS URL without credentials, query, or fragment; HTTP is allowed only on loopback.");
        }
        if (apiKey == null || apiKey.isBlank() || apiKey.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("SIMPLEMAIL_API_KEY must be configured and contain no control characters.");
        }
        if (sender == null || sender.isBlank() || sender.length() > 254 || !sender.matches("[^\\s@]+@[^\\s@]+")
                || sender.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("SIMPLEMAIL_SENDER_EMAIL must be a valid address.");
        }
        if (timeout == null || timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("SIMPLEMAIL_TIMEOUT must be positive.");
        }
    }

    @Override
    public String toString() { return "SimpleMailProperties[redacted]"; }
}
