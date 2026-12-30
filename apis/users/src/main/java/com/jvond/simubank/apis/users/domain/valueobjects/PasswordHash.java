package com.jvond.simubank.apis.users.domain.valueobjects;

import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;

/**
 * <p><strong>en-US:</strong> Opaque encoded password hash produced by the shared hashing port.
 * Its string representation hides the value.</p>
 * <p><strong>pt-BR:</strong> Hash codificado opaco produzido pela porta compartilhada de hash.
 * Sua representação textual oculta o valor.</p>
 */
public record PasswordHash(String value) {
    public PasswordHash {
        if (value == null || value.isBlank() || value.length() > 512
            || value.chars().anyMatch(c -> c < 33 || c > 126)) {
            throw new InvalidUserDataException(
                "An encoded password hash of at most 512 printable ASCII characters is required.");
        }
    }

    @Override
    public String toString() {
        return "PasswordHash[redacted]";
    }
}
