package com.jvond.simubank.shared.configs;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import reactor.core.scheduler.Scheduler;
import java.util.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
class PasswordHashingConfigurationTest {
    private static final String PEPPER = Base64.getEncoder().encodeToString(new byte[32]);
    private final ApplicationContextRunner context = new ApplicationContextRunner()
        .withUserConfiguration(PasswordHashingConfiguration.class);

    @Test
    void bindsRequiredPepperFromEnvironmentAndUsesLowCostDefaults() {
        context
            .withInitializer(app -> app.getEnvironment()
                .getPropertySources()
                .addFirst(new SystemEnvironmentPropertySource("test-env", Map.of("PASSWORD_PEPPER", PEPPER))))
            .withPropertyValues("shared.password-hashing.pepper=${PASSWORD_PEPPER}")
            .run(app -> {
                assertThat(app).hasNotFailed()
                    .hasSingleBean(PasswordHashingProperties.class)
                    .hasSingleBean(Scheduler.class);
                var p = app.getBean(PasswordHashingProperties.class);
                assertThat(p.memoryKiB()).isEqualTo(19456);
                assertThat(p.iterations()).isEqualTo(2);
                assertThat(p.parallelism()).isEqualTo(1);
                assertThat(p.saltLength()).isEqualTo(16);
                assertThat(p.hashLength()).isEqualTo(32);
                assertThat(p.maxConcurrency()).isEqualTo(1);
                assertThat(p.toString()).isEqualTo("PasswordHashingProperties[redacted]");
            });
    }

    @Test
    void allowsCostAndSchedulerOverridesThroughConfiguration() {
        context
            .withPropertyValues("shared.password-hashing.pepper=" + PEPPER,
                "shared.password-hashing.memory-kib=12288", "shared.password-hashing.iterations=3",
                "shared.password-hashing.parallelism=1", "shared.password-hashing.max-concurrency=2",
                "shared.password-hashing.queue-capacity=8")
            .run(app -> {
                assertThat(app).hasNotFailed();
                var p = app.getBean(PasswordHashingProperties.class);
                assertThat(p.memoryKiB()).isEqualTo(12288);
                assertThat(p.iterations()).isEqualTo(3);
                assertThat(p.maxConcurrency()).isEqualTo(2);
                assertThat(p.queueCapacity()).isEqualTo(8);
            });
    }

    @Test
    void missingPepperPreventsStartupWithoutPrintingTheSecret() {
        context.run(app -> assertThat(app).hasFailed());
    }

    @Test
    void rejectsInvalidPepperAndInvalidResourceLimits() {
        for (String pepper : List.of("", "not base64", Base64.getEncoder().encodeToString(new byte[16]))) {
            var error = assertThrows(IllegalArgumentException.class,
                () -> new PasswordHashingProperties(pepper, 19456, 2, 1, 16, 32, 1, 64, 65536, 4, 2));
            assertThat(error.getMessage()).startsWith("PASSWORD_PEPPER must be Base64");
        }
        assertThrows(IllegalArgumentException.class,
            () -> new PasswordHashingProperties(PEPPER, 7, 2, 1, 16, 32, 1, 64, 65536, 4, 2));
        assertThrows(IllegalArgumentException.class,
            () -> new PasswordHashingProperties(PEPPER, 19456, 0, 1, 16, 32, 1, 64, 65536, 4, 2));
        assertThrows(IllegalArgumentException.class,
            () -> new PasswordHashingProperties(PEPPER, 19456, 2, 1, 16, 32, 0, 64, 65536, 4, 2));
        assertThrows(IllegalArgumentException.class,
            () -> new PasswordHashingProperties(PEPPER, 19456, 2, 1, 16, 32, 1, 64, 8192, 4, 2));
    }
}
