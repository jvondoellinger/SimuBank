package com.jvond.simubank.shared.exceptions;

/**
 * Falha técnica na gravação ou exclusão no repositório.
 * Exclusão de um identificador inexistente não representa uma falha.
 * Deve ser propagada como sinal de erro no publisher da operação.
 */
public class RepositoryWriteException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public RepositoryWriteException(String message) {
        super(message);
    }

    public RepositoryWriteException(String message, Throwable cause) {
        super(message, cause);
    }
}
