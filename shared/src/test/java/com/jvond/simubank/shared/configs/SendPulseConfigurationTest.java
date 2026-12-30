package com.jvond.simubank.shared.configs;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import java.time.Duration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SendPulseConfigurationTest {
    private final ApplicationContextRunner context = new ApplicationContextRunner()
        .withUserConfiguration(SendPulseConfiguration.class)
        .withPropertyValues("shared.email.sendpulse.username=test-private-user",
            "shared.email.sendpulse.password=test-private-password",
            "shared.email.sendpulse.sender=sender@example.invalid");

    @Test
    void bindsTypedSettingsAndRequiresVerifiedStartTlsAndFiniteSocketTimeouts() {
        context.run(application -> {
            assertThat(application).hasNotFailed().hasSingleBean(SendPulseProperties.class);
            var settings = application.getBean(SendPulseProperties.class);
            assertThat(settings.host()).isEqualTo("smtp-pulse.com");
            assertThat(settings.port()).isEqualTo(587);
            assertThat(settings.toString()).isEqualTo("SendPulseProperties[redacted]");
            var mail = application.getBean(JavaMailSenderImpl.class);
            var smtp = mail.getJavaMailProperties();
            assertThat(smtp.getProperty("mail.smtp.auth")).isEqualTo("true");
            assertThat(smtp.getProperty("mail.smtp.starttls.required")).isEqualTo("true");
            assertThat(smtp.getProperty("mail.smtp.ssl.checkserveridentity")).isEqualTo("true");
            assertThat(smtp.getProperty("mail.smtp.connectiontimeout")).isEqualTo("5000");
            assertThat(smtp.getProperty("mail.smtp.timeout")).isEqualTo("5000");
            assertThat(smtp.getProperty("mail.smtp.writetimeout")).isEqualTo("5000");
            assertThat(mail.getSession().getDebug()).isFalse();
        });
    }

    @Test
    void supportsImplicitTlsWithoutStartTlsDowngrade() {
        context.withPropertyValues("shared.email.sendpulse.security=TLS", "shared.email.sendpulse.port=465")
            .run(application -> {
                assertThat(application).hasNotFailed();
                var smtp = application.getBean(JavaMailSenderImpl.class).getJavaMailProperties();
                assertThat(smtp.getProperty("mail.smtp.ssl.enable")).isEqualTo("true");
                assertThat(smtp.getProperty("mail.smtp.starttls.enable")).isEqualTo("false");
            });
    }

    @Test
    void rejectsMissingCredentialsWithoutEchoingConfiguredSecrets() {
        new ApplicationContextRunner().withUserConfiguration(SendPulseConfiguration.class)
            .withPropertyValues("shared.email.sendpulse.username=test-private-user",
                "shared.email.sendpulse.sender=sender@example.invalid")
            .run(application -> {
                assertThat(application).hasFailed();
                for (Throwable failure = application.getStartupFailure(); failure != null; failure = failure
                    .getCause()) {
                    assertThat(failure.getMessage()).doesNotContain("test-private-user", "sender@example.invalid");
                }
            });
    }

    @Test
    void rejectsRemotePlaintextInvalidSettingsAndHeaderInjection() {
        assertThrows(IllegalArgumentException.class, () -> settings("remote.example.invalid",
            "sender@example.invalid", SendPulseProperties.Security.NONE, Duration.ofSeconds(5)));
        assertThrows(IllegalArgumentException.class,
            () -> settings("127.0.0.1", "sender@example.invalid\r\nBcc: hidden@example.invalid",
                SendPulseProperties.Security.NONE, Duration.ofSeconds(5)));
        assertThrows(IllegalArgumentException.class, () -> settings("127.0.0.1", "sender@example.invalid",
            SendPulseProperties.Security.NONE, Duration.ZERO));
    }

    private SendPulseProperties settings(
        String host,
        String sender,
        SendPulseProperties.Security security,
        Duration timeout) {
        return new SendPulseProperties(host, 587, "test-user", "test-password", sender, security, timeout,
            Duration.ofSeconds(15), 1, 8);
    }
}
