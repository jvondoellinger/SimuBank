package com.jvond.simubank.apis.users.domain.policies;

import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;

/**
 * <p><strong>en-US:</strong> Initial password policy: 15 to 128 UTF-16 code units, allowing spaces
 * and Unicode without composition rules or normalization. Does not retain the supplied value.</p>
 * <p><strong>pt-BR:</strong> Política inicial: 15 a 128 unidades UTF-16, permitindo espaços e Unicode,
 * sem regras de composição ou normalização. Não retém o valor fornecido.</p>
 */
public final class UserPasswordPolicy {
    public static final int MIN_LENGTH = 15;
    public static final int MAX_LENGTH = 128;

    private UserPasswordPolicy() {
    }

    public static void validate(String password) {
        if (password == null || password.isBlank() || password.length() < MIN_LENGTH
            || password.length() > MAX_LENGTH) {
            throw new InvalidUserDataException(
                "Password must contain between 15 and 128 characters and must not be blank.");
        }
        for (int i = 0; i < password.length(); i++) {
            char current = password.charAt(i);
            if (Character.isHighSurrogate(current)) {
                if (i + 1 >= password.length() || !Character.isLowSurrogate(password.charAt(++i))) {
                    throw new InvalidUserDataException("Password must contain valid Unicode.");
                }
            } else if (Character.isLowSurrogate(current)) {
                throw new InvalidUserDataException("Password must contain valid Unicode.");
            }
        }
    }
}
