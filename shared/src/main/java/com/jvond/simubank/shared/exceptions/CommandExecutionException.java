package com.jvond.simubank.shared.exceptions;

/**
 * Falha na execução de um comando.
 * Deve ser propagada como sinal de erro no Mono retornado pelo handler.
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
