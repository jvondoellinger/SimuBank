package com.jvond.simubank.shared.exceptions;

/**
 * Falha técnica na leitura do repositório, incluindo consultas de existência.
 * Ausência de resultados não representa uma falha de leitura.
 * Deve ser propagada como sinal de erro no publisher da operação.
 */
public class RepositoryReadException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public RepositoryReadException(String message) {
        super(message);
    }

    public RepositoryReadException(String message, Throwable cause) {
        super(message, cause);
    }
}
