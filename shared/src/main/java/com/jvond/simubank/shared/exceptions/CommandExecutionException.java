package com.jvond.simubank.shared.exceptions;

/**
 * <p><strong>en-US:</strong> Command execution failure. Must be propagated as an error signal in the Mono
 *     returned by the handler.</p>
 *
 * <p><strong>pt-BR:</strong> Falha na execução de um comando. Deve ser propagada como sinal de erro no Mono
 *     retornado pelo handler.</p>
 */
public class CommandExecutionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CommandExecutionException(String message) {
        super(message);
    }

    public CommandExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
