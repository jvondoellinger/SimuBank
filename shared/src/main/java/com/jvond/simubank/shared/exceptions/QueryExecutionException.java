package com.jvond.simubank.shared.exceptions;

/**
 * Falha na execução de uma query, distinta da ausência de resultados.
 * Deve ser propagada como sinal de erro no Mono retornado pelo handler.
 */
public class QueryExecutionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public QueryExecutionException(String message) {
        super(message);
    }

    public QueryExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
