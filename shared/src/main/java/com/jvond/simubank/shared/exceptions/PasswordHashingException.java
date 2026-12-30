package com.jvond.simubank.shared.exceptions;

/**
 * <p><strong>en-US:</strong> Sanitized technical password hashing failure; contains no secret data.</p>
 * <p><strong>pt-BR:</strong> Falha técnica sanitizada de hash de senha; não contém dados secretos.</p>
 */
public final class PasswordHashingException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public PasswordHashingException() {
        super("Could not process the password hash.");
    }
}
