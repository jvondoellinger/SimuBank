package com.jvond.simubank.shared.exceptions;

/**
 * <p><strong>en-US:</strong> Technical repository write or deletion failure. Deleting a nonexistent
 *     identifier is not a failure. Must be propagated as an error signal in the operation publisher.</p>
 *
 * <p><strong>pt-BR:</strong> Falha técnica na gravação ou exclusão no repositório. Exclusão de um
 *     identificador inexistente não representa uma falha. Deve ser propagada como sinal de erro no publisher
 *     da operação.</p>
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
