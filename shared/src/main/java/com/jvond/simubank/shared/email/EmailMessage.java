package com.jvond.simubank.shared.email;

import java.net.URI;
import java.util.Set;

/**
 * <p><strong>en-US:</strong> Provider-independent email content, with an optional application URL
 * and action. Its string representation redacts all contents.</p>
 * <p><strong>pt-BR:</strong> Conteúdo de e-mail independente do provedor, com URL da aplicação
 * e ação opcionais. Sua representação textual oculta todo o conteúdo.</p>
 */
public record EmailMessage(
    String recipient,
    String subject,
    String body,
    URI applicationUrl,
    String actionText,
    URI actionUrl) {
    public EmailMessage {
        if (recipient == null || recipient.length() > 254 || !recipient.matches("[^\\s@]+@[^\\s@]+")
            || recipient.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Email recipient must be a valid address.");
        }
        if (subject == null || subject.isBlank() || subject.chars().anyMatch(Character::isISOControl)
            || body == null || body.isBlank()) {
            throw new IllegalArgumentException(
                "Email subject and body are required; subject must not contain control characters.");
        }
        if ((actionText == null) != (actionUrl == null) || (actionText != null && actionText.isBlank())) {
            throw new IllegalArgumentException("Email action requires both text and URL.");
        }
        if (applicationUrl != null) {
            requireSecureUrl(applicationUrl, false);
        }
        if (actionUrl != null) {
            requireSecureUrl(actionUrl, true);
        }
    }

    public EmailMessage(String recipient, String subject, String body) {
        this(recipient, subject, body, null, null, null);
    }

    @Override
    public String toString() {
        return "EmailMessage[redacted]";
    }

    private static void requireSecureUrl(URI uri, boolean allowQuery) {
        boolean loopback = Set.of("localhost", "127.0.0.1", "[::1]")
            .contains(uri.getHost() == null ? "" : uri.getHost());
        if (uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null
            || (!allowQuery && uri.getQuery() != null) || !("https".equalsIgnoreCase(uri.getScheme())
                || (loopback && "http".equalsIgnoreCase(uri.getScheme())))) {
            throw new IllegalArgumentException(
                "Email URLs require HTTPS without embedded credentials or fragment; HTTP is allowed only on loopback.");
        }
    }
}
