package com.jvond.simubank.shared.configs;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import java.util.Arrays;
import java.util.Base64;

/**
 * <p><strong>en-US:</strong> Argon2id costs, verification limits, worker limits, and a required
 * Base64 pepper of at least 32 bytes. Configuration values are hidden in string output.</p>
 * <p><strong>pt-BR:</strong> Custos do Argon2id, limites de verificação e execução, e pepper
 * Base64 obrigatório de pelo menos 32 bytes. Valores são ocultados na representação textual.</p>
 */
@ConfigurationProperties("shared.password-hashing")
public record PasswordHashingProperties(
    String pepper,
    @DefaultValue("19456") int memoryKiB,
    @DefaultValue("2") int iterations,
    @DefaultValue("1") int parallelism,
    @DefaultValue("16") int saltLength,
    @DefaultValue("32") int hashLength,
    @DefaultValue("1") int maxConcurrency,
    @DefaultValue("64") int queueCapacity,
    @DefaultValue("65536") int verificationMaxMemoryKiB,
    @DefaultValue("4") int verificationMaxIterations,
    @DefaultValue("2") int verificationMaxParallelism) {
    public PasswordHashingProperties {
        byte[] decoded = null;
        try {
            if (pepper == null || pepper.isBlank()) {
                throw new IllegalArgumentException();
            }
            decoded = Base64.getDecoder().decode(pepper);
            if (decoded.length < 32 || decoded.length > 64) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("PASSWORD_PEPPER must be Base64 encoding 32 to 64 random bytes.");
        } finally {
            if (decoded != null) {
                Arrays.fill(decoded, (byte) 0);
            }
        }
        if (parallelism < 1 || parallelism > 4 || memoryKiB < 8 * parallelism || memoryKiB > 262144
            || iterations < 1 || iterations > 10 || saltLength < 16 || saltLength > 64 || hashLength < 32
            || hashLength > 64 || maxConcurrency < 1 || queueCapacity < 1 || verificationMaxMemoryKiB < memoryKiB
            || verificationMaxMemoryKiB > 262144 || verificationMaxIterations < iterations
            || verificationMaxIterations > 10 || verificationMaxParallelism < parallelism
            || verificationMaxParallelism > 4) {
            throw new IllegalArgumentException(
                "Password hashing costs and verification/worker limits must be valid.");
        }
    }

    @Override
    public String toString() {
        return "PasswordHashingProperties[redacted]";
    }
}
