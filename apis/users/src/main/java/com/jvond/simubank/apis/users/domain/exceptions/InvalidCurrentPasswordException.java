package com.jvond.simubank.apis.users.domain.exceptions;

/**
 * <p><strong>en-US:</strong> The supplied current password did not verify.</p>
 * <p><strong>pt-BR:</strong> A senha atual fornecida não foi confirmada.</p>
 */
public final class InvalidCurrentPasswordException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public InvalidCurrentPasswordException() {
        super("The current password could not be verified.");
    }
}
