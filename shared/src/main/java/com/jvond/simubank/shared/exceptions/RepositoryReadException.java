package com.jvond.simubank.shared.exceptions;

/**
 * <p><strong>en-US:</strong> Technical repository read failure, including existence checks. Missing results
 *     are not read failures. Must be propagated as an error signal in the operation publisher.</p>
 *
 * <p><strong>pt-BR:</strong> Falha técnica na leitura do repositório, incluindo consultas de existência.
 *     Ausência de resultados não representa uma falha de leitura. Deve ser propagada como sinal de erro no
 *     publisher da operação.</p>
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
