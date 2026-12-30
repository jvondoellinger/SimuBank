package com.jvond.simubank.apis.authentication.configs;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@ConfigurationProperties("authentication.sessions")
public record SessionProperties(int maxActive) {

    public SessionProperties {
        if (maxActive < 1 || maxActive > 100)
            throw new IllegalArgumentException("Invalid active session limit.");
    }
    @Configuration
    @EnableConfigurationProperties(SessionProperties.class)
    static class Registration {
    }
}
