package com.jvond.simubank.shared.configs;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;

class SimpleMailConfigurationTest {
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(SimpleMailConfiguration.class);

    @Test void bindsEnvironmentValuesToOneTypedConfigurationBean() {
        context.withInitializer(application -> application.getEnvironment().getPropertySources().addFirst(
                new SystemEnvironmentPropertySource("test-environment", Map.of(
                        "SIMPLEMAIL_API_URL", "https://provider.example.invalid/send",
                        "SIMPLEMAIL_API_KEY", "fake-private-key",
                        "SIMPLEMAIL_SENDER_EMAIL", "sender@example.invalid",
                        "SIMPLEMAIL_DEV_MODE", "true", "SIMPLEMAIL_TIMEOUT", "2s"))))
                .withPropertyValues("shared.email.simplemail.endpoint=${SIMPLEMAIL_API_URL}",
                        "shared.email.simplemail.api-key=${SIMPLEMAIL_API_KEY}",
                        "shared.email.simplemail.sender=${SIMPLEMAIL_SENDER_EMAIL}",
                        "shared.email.simplemail.dev-mode=${SIMPLEMAIL_DEV_MODE:false}",
                        "shared.email.simplemail.timeout=${SIMPLEMAIL_TIMEOUT:5s}")
                .run(application -> {
                    assertThat(application).hasNotFailed().hasSingleBean(SimpleMailProperties.class);
                    var properties = application.getBean(SimpleMailProperties.class);
                    assertThat(properties.endpoint()).isEqualTo(URI.create("https://provider.example.invalid/send"));
                    assertThat(properties.apiKey()).isEqualTo("fake-private-key");
                    assertThat(properties.sender()).isEqualTo("sender@example.invalid");
                    assertThat(properties.devMode()).isTrue();
                    assertThat(properties.timeout()).isEqualTo(Duration.ofSeconds(2));
                    assertThat(properties.toString()).isEqualTo("SimpleMailProperties[redacted]");
                });
    }

    @Test void keepsNonSensitiveDefaultsWhenOptionalSettingsAreAbsent() {
        context.withPropertyValues("shared.email.simplemail.endpoint=https://provider.example.invalid/send",
                "shared.email.simplemail.api-key=fake-private-key",
                "shared.email.simplemail.sender=sender@example.invalid")
                .run(application -> {
                    assertThat(application).hasNotFailed();
                    var properties = application.getBean(SimpleMailProperties.class);
                    assertThat(properties.devMode()).isFalse();
                    assertThat(properties.timeout()).isEqualTo(Duration.ofSeconds(5));
                });
    }

    @Test void failsStartupForMissingRequiredSettingsWithoutExposingOtherValues() {
        context.withPropertyValues("shared.email.simplemail.endpoint=https://provider.example.invalid/send",
                "shared.email.simplemail.api-key=fake-private-key")
                .run(application -> {
                    assertThat(application).hasFailed();
                    for (Throwable error = application.getStartupFailure(); error != null; error = error.getCause()) {
                        assertThat(error.getMessage()).doesNotContain("fake-private-key", "provider.example.invalid");
                    }
                });
    }
}
