package com.jvond.simubank.apis.authentication.configs;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import java.util.List;
import java.time.Duration;

@ConfigurationProperties("authentication.http")
public record AuthenticationCookieProperties(String accessCookie, String refreshCookie, boolean secure,
        String sameSite, List<String> allowedOrigins, int maxRequests, Duration rateWindow) {
    public AuthenticationCookieProperties {
        if (accessCookie == null || refreshCookie == null || accessCookie.equals(refreshCookie)
                || !List.of("Lax", "Strict", "None").contains(sameSite)
                || secure && (!accessCookie.startsWith("__Host-") || !refreshCookie.startsWith("__Host-"))
                || !secure && (accessCookie.startsWith("__Host-") || refreshCookie.startsWith("__Host-") || sameSite.equals("None"))
                || maxRequests < 1 || rateWindow == null || rateWindow.toSeconds() < 1)
            throw new IllegalArgumentException("Invalid authentication HTTP settings.");
        allowedOrigins = List.copyOf(allowedOrigins);
    }
    @Configuration
    @EnableConfigurationProperties(AuthenticationCookieProperties.class)
    static class Registration {}
}
