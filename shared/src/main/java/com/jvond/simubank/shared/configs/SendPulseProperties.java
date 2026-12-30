package com.jvond.simubank.shared.configs;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import java.time.Duration;
import java.util.Set;

/**
 * <p><strong>en-US:</strong> Validated SMTP settings supplied through external configuration.</p>
 * <p><strong>pt-BR:</strong> Configurações SMTP validadas e fornecidas por configuração externa.</p>
 */
@ConfigurationProperties("shared.email.sendpulse")
public record SendPulseProperties(
    @DefaultValue("smtp-pulse.com") String host,
    @DefaultValue("587") int port,
    String username,
    String password,
    String sender,
    @DefaultValue("STARTTLS") Security security,
    @DefaultValue("5s") Duration socketTimeout,
    @DefaultValue("15s") Duration deliveryTimeout,
    @DefaultValue("2") int maxConcurrency,
    @DefaultValue("64") int queueCapacity) {
    public enum Security {
        STARTTLS, TLS, NONE
    }

    public SendPulseProperties {
        if (host == null || host.isBlank()
            || host.chars().anyMatch(c -> Character.isWhitespace(c) || Character.isISOControl(c))
            || host.contains("/") || host.contains("@") || port < 1 || port > 65535) {
            throw new IllegalArgumentException("SendPulse SMTP host and port must be valid.");
        }
        if (username == null || username.isBlank() || username.chars().anyMatch(Character::isISOControl)
            || password == null || password.isBlank() || password.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("SendPulse SMTP credentials must be configured.");
        }
        if (sender == null || sender.length() > 254 || !sender.matches("[^\\s@]+@[^\\s@]+")
            || sender.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("SendPulse sender must be a valid email address.");
        }
        if (security == null
            || (security == Security.NONE && !Set.of("localhost", "127.0.0.1", "::1", "[::1]").contains(host))) {
            throw new IllegalArgumentException(
                "SMTP requires TLS; plaintext is allowed only on loopback for local testing.");
        }
        if (socketTimeout == null || socketTimeout.toMillis() < 1 || socketTimeout.toMillis() > Integer.MAX_VALUE
            || deliveryTimeout == null || deliveryTimeout.isNegative() || deliveryTimeout.isZero()
            || maxConcurrency < 1 || queueCapacity < 1) {
            throw new IllegalArgumentException("SendPulse timeouts and worker limits must be positive and valid.");
        }
    }

    @Override
    public String toString() {
        return "SendPulseProperties[redacted]";
    }
}
